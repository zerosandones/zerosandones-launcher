package app.minimallauncher.data

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import app.minimallauncher.apps.AppEntry
import app.minimallauncher.apps.AppKey
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class LauncherSettingsTest {

    @get:Rule
    val folder = TemporaryFolder()

    private val a = AppKey("a", "a.Main", 0)
    private val b = AppKey("b", "b.Main", 0)
    private val c = AppKey("c", "c.Main", 0)
    private val apps = listOf(AppEntry(a, "Alpha"), AppEntry(b, "Beta"), AppEntry(c, "Gamma"))

    @Test
    fun `hiding removes an app from the list and home screen`() {
        val settings = LauncherSettings(favourites = listOf(a, b)).withHidden(a, true)
        val lists = apps.applySettings(settings)
        assertEquals(listOf(b, c), lists.visible.map { it.key })
        assertEquals(listOf(b), lists.favourites.map { it.key })
        assertEquals(listOf(a), lists.hidden.map { it.key })
        assertEquals(3, apps.applySettings(settings.withHidden(a, false)).visible.size)
    }

    @Test
    fun `renaming changes the label and sort order but keeps the original name`() {
        val lists = apps.applySettings(LauncherSettings().withName(a, "  Zed\n "))
        assertEquals(listOf("Beta", "Gamma", "Zed"), lists.visible.map { it.label })
        assertEquals("Alpha", lists.visible.last().originalLabel)
    }

    @Test
    fun `blank name restores the original`() {
        assertEquals(LauncherSettings(), LauncherSettings().withName(a, "Zed").withName(a, "  "))
    }

    @Test
    fun `favourites keep their order and ignore uninstalled apps`() {
        val gone = AppKey("gone", "gone.Main", 0)
        val lists = apps.applySettings(LauncherSettings(favourites = listOf(c, gone, a)))
        assertEquals(listOf(c, a), lists.favourites.map { it.key })
    }

    @Test
    fun `adding a favourite twice has no effect`() {
        val once = LauncherSettings().withFavourite(a, true)
        assertEquals(once, once.withFavourite(a, true))
    }

    @Test
    fun `moving a favourite skips ones that are not shown and stops at the ends`() {
        val settings = LauncherSettings(favourites = listOf(a, b, c))
        assertEquals(listOf(c, a, b), settings.withFavouriteMoved(c, true, setOf(a, c)).favourites)
        assertEquals(listOf(b, a, c), settings.withFavouriteMoved(a, false, setOf(a, b, c)).favourites)
        assertEquals(settings, settings.withFavouriteMoved(a, true, setOf(a, b, c)))
    }

    @Test
    fun `toolbar holds five apps and only missing ones make way`() {
        val keys = (1..7).map { AppKey("p$it", "Main", 0) }
        val full = keys.take(6).fold(LauncherSettings()) { s, key -> s.withInToolbar(key, true, keys.toSet()) }
        assertEquals(keys.take(5), full.toolbar)
        val shown = keys.toSet() - keys[1]
        assertEquals(listOf(keys[0], keys[2], keys[3], keys[4], keys[6]), full.withInToolbar(keys[6], true, shown).toolbar)
        assertEquals(listOf(keys[2], keys[0], keys[1], keys[3], keys[4]), full.withToolbarMoved(keys[2], true, shown).toolbar)
        assertEquals(keys.subList(1, 5), full.withHidden(keys[0], true).toolbar)
        assertEquals(keys.subList(0, 4), full.withInToolbar(keys[4], false, shown).toolbar)
    }

    @Test
    fun `settings are still there when the file is reopened`() = runBlocking {
        val file = File(folder.root, "test.preferences_pb")
        val expected = LauncherSettings(
            listOf(c, a), listOf(b, c), setOf(b), mapOf(a to "My app / tab"),
            Appearance(ThemeMode.DARK, false, 135, "serif", 0xFF112233.toInt(), 20, true, "some.pack"),
        )
        withStore(file) { store -> store.update { expected } }
        withStore(file) { store -> assertEquals(expected, store.settings.first()) }
    }

    @Test
    fun `keeps the text size chosen in version 0,1`() = runBlocking {
        val job = Job()
        val data = PreferenceDataStoreFactory.create(scope = CoroutineScope(Dispatchers.IO + job)) { File(folder.root, "old.preferences_pb") }
        data.edit { it[stringPreferencesKey("text_size")] = "LARGE" }
        val store = SettingsStore(data)
        assertEquals(125, store.settings.first().appearance.textSize)
        store.update { it.copy(appearance = it.appearance.copy(textSize = 90)) }
        assertEquals(90, store.settings.first().appearance.textSize)
        job.cancelAndJoin()
    }

    private suspend fun withStore(file: File, block: suspend (SettingsStore) -> Unit) {
        val job = Job()
        block(SettingsStore(PreferenceDataStoreFactory.create(scope = CoroutineScope(Dispatchers.IO + job)) { file }))
        job.cancelAndJoin()
    }
}
