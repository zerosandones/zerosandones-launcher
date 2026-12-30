package app.minimallauncher.panel

import org.json.JSONObject
import org.xmlpull.v1.XmlPullParser
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale
import kotlin.math.roundToInt

data class Place(val name: String, val latitude: Double, val longitude: Double)

data class Weather(val place: String, val code: Int, val low: Int, val high: Int, val unit: String, val rainChance: Int?)

// Weather from Open-Meteo: free for personal use, with no account or key.

fun placeUrl(name: String, locale: Locale) =
    "https://geocoding-api.open-meteo.com/v1/search?count=10&format=json&language=${locale.language}&name=${name.trim().encoded()}"

/** Prefers a match in the phone's own country, since many places share a name. */
fun parsePlace(json: String, locale: Locale): Place? {
    val results = JSONObject(json).optJSONArray("results") ?: return null
    val places = (0 until results.length()).map { results.getJSONObject(it) }
    val best = places.firstOrNull { it.optString("country_code") == locale.country } ?: places.firstOrNull() ?: return null
    return Place(best.getString("name"), best.getDouble("latitude"), best.getDouble("longitude"))
}

fun weatherUrl(place: Place, locale: Locale) = "https://api.open-meteo.com/v1/forecast" +
    "?latitude=${place.latitude}&longitude=${place.longitude}&timezone=auto&forecast_days=1" +
    "&daily=weather_code,temperature_2m_max,temperature_2m_min,precipitation_probability_max" +
    if (locale.country == "US") "&temperature_unit=fahrenheit" else ""

fun parseWeather(json: String, place: Place): Weather {
    val root = JSONObject(json)
    val today = root.getJSONObject("daily")
    fun first(name: String) = today.getJSONArray(name)
    return Weather(
        place = place.name,
        code = first("weather_code").getInt(0),
        low = first("temperature_2m_min").getDouble(0).roundToInt(),
        high = first("temperature_2m_max").getDouble(0).roundToInt(),
        unit = root.getJSONObject("daily_units").getString("temperature_2m_max"),
        rainChance = first("precipitation_probability_max").let { if (it.isNull(0)) null else it.getInt(0) },
    )
}

/**
 * Google News, whose feed may only be used in a personal feed reader. So headlines are shown as they
 * are, linked to the source, and are never given to the model.
 */
fun newsUrl(topics: String, locale: Locale): String {
    val country = locale.country.ifEmpty { "US" }
    val edition = "hl=${locale.language}-$country&gl=$country&ceid=$country:${locale.language}"
    val words = topics.split(',').map { it.trim() }.filter { it.isNotEmpty() }
    if (words.isEmpty()) return "https://news.google.com/rss/headlines/section/topic/WORLD?$edition"
    val query = words.joinToString(" OR ", prefix = "(", postfix = ") when:1d") { if (' ' in it) "\"$it\"" else it }
    return "https://news.google.com/rss/search?q=${query.encoded()}&$edition"
}

fun parseHeadlines(parser: XmlPullParser, count: Int): List<Headline> {
    val headlines = mutableListOf<Headline>()
    var inItem = false
    var tag = ""
    var title = ""
    var link = ""
    while (headlines.size < count) {
        when (parser.next()) {
            XmlPullParser.END_DOCUMENT -> break
            XmlPullParser.START_TAG -> {
                tag = parser.name
                if (tag == "item") {
                    inItem = true
                    title = ""
                    link = ""
                }
            }
            XmlPullParser.TEXT -> if (inItem) {
                if (tag == "title") title += parser.text
                if (tag == "link") link += parser.text
            }
            XmlPullParser.END_TAG -> {
                if (parser.name == "item") {
                    inItem = false
                    if (title.isNotBlank() && link.trim().startsWith("https://")) {
                        headlines += Headline(title.replace(Regex("\\s+"), " ").trim(), link.trim())
                    }
                }
                tag = ""
            }
        }
    }
    return headlines
}

/** @throws java.io.IOException if the page can't be fetched. */
fun <T> fetch(url: String, read: (java.io.InputStream) -> T): T {
    val connection = URL(url).openConnection() as HttpURLConnection
    connection.connectTimeout = 10_000
    connection.readTimeout = 10_000
    try {
        return connection.inputStream.use(read)
    } finally {
        connection.disconnect()
    }
}

private fun String.encoded(): String = URLEncoder.encode(this, "UTF-8")
