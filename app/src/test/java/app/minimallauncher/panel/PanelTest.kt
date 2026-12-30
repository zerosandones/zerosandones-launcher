package app.minimallauncher.panel

import app.minimallauncher.testXmlParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.Locale

class PanelTest {

    private val nz = Locale.forLanguageTag("en-NZ")

    private fun at(hour: Int, minute: Int = 0, day: Int = 10) =
        ZonedDateTime.of(2026, 3, day, hour, minute, 0, 0, ZoneId.of("Pacific/Auckland"))

    private fun updated(time: ZonedDateTime) = time.toInstant().toEpochMilli().let { PanelState(updatedAt = it, attemptedAt = it) }

    @Test
    fun `is due once after each refresh hour`() {
        assertTrue(PanelState().isDue(at(3)))
        assertFalse(updated(at(7, 5)).isDue(at(11, 59)))
        assertTrue(updated(at(7, 5)).isDue(at(12)))
        assertFalse(updated(at(18, day = 9)).isDue(at(6, 59)))
        assertTrue(updated(at(17, day = 9)).isDue(at(6, 59)))
    }

    @Test
    fun `waits half an hour after a failure`() {
        val failed = updated(at(7, 5)).copy(attemptedAt = at(12, 5).toInstant().toEpochMilli())
        assertFalse(failed.isDue(at(12, 34)))
        assertTrue(failed.isDue(at(12, 35)))
    }

    @Test
    fun `prefers a place in the phone's own country`() {
        val json = """{"results":[{"name":"Hastings","latitude":50.8,"longitude":0.5,"country_code":"GB"},
            {"name":"Hastings","latitude":-39.6,"longitude":176.8,"country_code":"NZ"}]}"""
        assertEquals(-39.6, parsePlace(json, nz)!!.latitude, 0.0)
        assertEquals(50.8, parsePlace(json, Locale.CANADA)!!.latitude, 0.0)
        assertNull(parsePlace("""{"generationtime_ms":0.5}""", nz))
    }

    @Test
    fun `reads today's weather, with or without a rain chance`() {
        fun json(rain: String) = """{"daily_units":{"temperature_2m_max":"°C"},"daily":{"weather_code":[51],
            "temperature_2m_max":[20.6],"temperature_2m_min":[-0.4],"precipitation_probability_max":[$rain]}}"""
        val place = Place("Napier", 0.0, 0.0)
        assertEquals(Weather("Napier", 51, 0, 21, "°C", 75), parseWeather(json("75"), place))
        assertNull(parseWeather(json("null"), place).rainChance)
    }

    @Test
    fun `reads headlines from items only and skips unsafe links`() {
        val xml = """<rss><channel><title>Google News</title><link>https://news.google.com</link>
            <item><title>One &amp; only - Site</title><link>https://a.example/1</link></item>
            <item><title>Bad</title><link>javascript:alert(1)</link></item>
            <item><title>Two</title><link>https://a.example/2</link></item>
            <item><title>Three</title><link>https://a.example/3</link></item></channel></rss>"""
        val expected = listOf(Headline("One & only - Site", "https://a.example/1"), Headline("Two", "https://a.example/2"))
        assertEquals(expected, parseHeadlines(testXmlParser(xml), 2))
        assertEquals(3, parseHeadlines(testXmlParser(xml), 9).size)
    }

    @Test
    fun `builds news addresses`() {
        assertEquals("https://news.google.com/rss/headlines/section/topic/WORLD?hl=en-NZ&gl=NZ&ceid=NZ:en", newsUrl(" ", nz))
        val url = newsUrl("rugby, climate change&x=1", nz)
        assertTrue(url, "q=%28rugby+OR+%22climate+change%26x%3D1%22%29+when%3A1d&hl=en-NZ" in url)
    }

    @Test
    fun `prompt has the date, weather and request`() {
        val prompt = panelPrompt(" A joke ", "Napier: rain", at(7), nz)
        listOf("Tuesday 10 March 2026, 07:00", "in English", "Napier: rain", "should be: A joke").forEach { assertTrue(prompt, it in prompt) }
        assertFalse("weather:" in panelPrompt("A joke", "", at(7), nz))
    }

    @Test
    fun `tidies the model's text`() {
        assertEquals("Go for a walk, it's dry - enjoy!", cleanNote(" \"**Go** for a walk, it's dry - enjoy!\" "))
        assertEquals("One\nTwo", cleanNote("# One\n- Two"))
    }
}
