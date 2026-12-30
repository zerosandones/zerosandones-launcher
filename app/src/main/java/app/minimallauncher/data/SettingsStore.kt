package app.minimallauncher.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import app.minimallauncher.apps.AppKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(
    name = "settings",
    // Losing the choices is better than a home screen that crashes on every start.
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
)

class SettingsStore(private val store: DataStore<Preferences>) {

    constructor(context: Context) : this(context.dataStore)

    val settings: Flow<LauncherSettings> = store.data.map { it.toSettings() }

    suspend fun update(change: (LauncherSettings) -> LauncherSettings) {
        store.edit { prefs -> prefs.write(change(prefs.toSettings())) }
    }

    private fun Preferences.toSettings() = LauncherSettings(
        favourites = this[FAVOURITES].orEmpty().lines().mapNotNull(AppKey::decode).distinct(),
        toolbar = this[TOOLBAR].orEmpty().lines().mapNotNull(AppKey::decode).distinct(),
        hidden = this[HIDDEN].orEmpty().mapNotNull(AppKey::decode).toSet(),
        renames = this[RENAMES].orEmpty().mapNotNull { line ->
            AppKey.decode(line.substringBefore('\t'))?.let { it to line.substringAfter('\t') }
        }.toMap(),
        appearance = Appearance(
            theme = enumOrDefault(this[THEME], ThemeMode.SYSTEM),
            wallpaperColours = this[WALLPAPER_COLOURS] ?: true,
            textSize = (this[TEXT_PERCENT] ?: oldTextSize()).coerceIn(TEXT_SIZES),
            font = this[FONT].orEmpty(),
            homeTextColour = this[HOME_TEXT_COLOUR],
            homeTint = (this[HOME_TINT] ?: 40).coerceIn(0, 100),
            showIcons = this[SHOW_ICONS] ?: false,
            iconPack = this[ICON_PACK]?.ifEmpty { null },
        ),
    )

    /** Version 0.1 offered three sizes. */
    private fun Preferences.oldTextSize() = when (this[OLD_TEXT_SIZE]) {
        "SMALL" -> 85
        "LARGE" -> 125
        else -> 100
    }

    private inline fun <reified T : Enum<T>> enumOrDefault(name: String?, default: T): T =
        enumValues<T>().firstOrNull { it.name == name } ?: default

    private fun MutablePreferences.write(settings: LauncherSettings) {
        this[FAVOURITES] = settings.favourites.joinToString("\n") { it.encode() }
        this[TOOLBAR] = settings.toolbar.joinToString("\n") { it.encode() }
        this[HIDDEN] = settings.hidden.map { it.encode() }.toSet()
        this[RENAMES] = settings.renames.map { (key, name) -> "${key.encode()}\t$name" }.toSet()
        val appearance = settings.appearance
        this[THEME] = appearance.theme.name
        this[WALLPAPER_COLOURS] = appearance.wallpaperColours
        this[TEXT_PERCENT] = appearance.textSize
        this[FONT] = appearance.font
        if (appearance.homeTextColour == null) remove(HOME_TEXT_COLOUR) else this[HOME_TEXT_COLOUR] = appearance.homeTextColour
        this[HOME_TINT] = appearance.homeTint
        this[SHOW_ICONS] = appearance.showIcons
        this[ICON_PACK] = appearance.iconPack.orEmpty()
    }

    private companion object {
        val FAVOURITES = stringPreferencesKey("favourites")
        val TOOLBAR = stringPreferencesKey("toolbar")
        val HIDDEN = stringSetPreferencesKey("hidden")
        val RENAMES = stringSetPreferencesKey("renames")
        val THEME = stringPreferencesKey("theme")
        val WALLPAPER_COLOURS = booleanPreferencesKey("wallpaper_colours")
        val OLD_TEXT_SIZE = stringPreferencesKey("text_size")
        val TEXT_PERCENT = intPreferencesKey("text_percent")
        val FONT = stringPreferencesKey("font")
        val HOME_TEXT_COLOUR = intPreferencesKey("home_text_colour")
        val HOME_TINT = intPreferencesKey("home_tint")
        val SHOW_ICONS = booleanPreferencesKey("show_icons")
        val ICON_PACK = stringPreferencesKey("icon_pack")
    }
}
