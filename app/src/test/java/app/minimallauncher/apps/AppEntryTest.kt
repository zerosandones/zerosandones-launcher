package app.minimallauncher.apps

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AppEntryTest {

    private fun app(label: String, pkg: String = label.lowercase(), work: Boolean = false) =
        AppEntry(AppKey(pkg, "$pkg.Main", if (work) 10 else 0), label, isWork = work)

    private fun List<AppEntry>.labels() = map { it.label }

    @Test
    fun `key survives encoding`() {
        val key = AppKey("com.example", "com.example.Main\$Alias", 10)
        assertEquals(key, AppKey.decode(key.encode()))
    }

    @Test
    fun `damaged keys are rejected`() {
        listOf("", "0/com.example", "x/com.example/Main", "0//Main", "0/a/b/c").forEach {
            assertNull(it, AppKey.decode(it))
        }
    }

    @Test
    fun `sorting ignores case`() {
        val apps = listOf(app("camera"), app("Zoom"), app("Books"), app("calendar"))
        assertEquals(listOf("Books", "calendar", "camera", "Zoom"), apps.sortedByLabel().labels())
    }

    @Test
    fun `personal app sorts before its work copy`() {
        val sorted = listOf(app("Mail", work = true), app("Mail")).sortedByLabel()
        assertEquals(listOf(false, true), sorted.map { it.isWork })
    }

    @Test
    fun `search ranks name start, then word start, then anywhere`() {
        val apps = listOf(app("Bitmap"), app("Google Maps"), app("Maps"))
        assertEquals(listOf("Maps", "Google Maps", "Bitmap"), apps.search("map").labels())
    }

    @Test
    fun `search ignores case, accents and outer spaces`() {
        val apps = listOf(app("Pokémon"), app("Clock"))
        assertEquals(listOf("Pokémon"), apps.search("  POKEM ").labels())
    }

    @Test
    fun `blank search keeps everything and no match gives nothing`() {
        val apps = listOf(app("Clock"), app("Maps"))
        assertEquals(apps, apps.search("  "))
        assertEquals(emptyList<AppEntry>(), apps.search("xyz"))
    }
}
