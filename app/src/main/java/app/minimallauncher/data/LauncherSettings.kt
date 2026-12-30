package app.minimallauncher.data

import app.minimallauncher.apps.AppEntry
import app.minimallauncher.apps.AppKey
import app.minimallauncher.apps.sortedByLabel

enum class ThemeMode { SYSTEM, LIGHT, DARK }

/** Percentages of the normal size. */
val TEXT_SIZES = 70..160

data class Appearance(
    val theme: ThemeMode = ThemeMode.SYSTEM,
    val wallpaperColours: Boolean = true,
    /** One of [TEXT_SIZES]. */
    val textSize: Int = 100,
    /** A font's id, or empty for the phone's own font. */
    val font: String = "",
    /** Home screen text as 0xAARRGGBB, or null to suit the picture. */
    val homeTextColour: Int? = null,
    /** How strongly the picture behind the home screen text is tinted, in percent. */
    val homeTint: Int = 40,
    val showIcons: Boolean = false,
    /** Package name of the chosen icon pack, or null for the apps' own icons. */
    val iconPack: String? = null,
)

data class LauncherSettings(
    /** In the order shown on the home screen. */
    val favourites: List<AppKey> = emptyList(),
    val hidden: Set<AppKey> = emptySet(),
    val renames: Map<AppKey, String> = emptyMap(),
    val appearance: Appearance = Appearance(),
) {
    fun withFavourite(key: AppKey, favourite: Boolean): LauncherSettings = when {
        !favourite -> copy(favourites = favourites - key)
        key in favourites -> this
        else -> copy(favourites = favourites + key)
    }

    /**
     * Moves a favourite past the nearest neighbour that is in [shown], so that favourites which are
     * currently unavailable (such as those in a paused work profile) don't swallow the move.
     */
    fun withFavouriteMoved(key: AppKey, up: Boolean, shown: Set<AppKey>): LauncherSettings {
        val from = favourites.indexOf(key)
        if (from < 0) return this
        val candidates = if (up) (from - 1 downTo 0) else (from + 1..favourites.lastIndex)
        val to = candidates.firstOrNull { favourites[it] in shown } ?: return this
        return copy(favourites = favourites.toMutableList().apply { add(to, removeAt(from)) })
    }

    /** Hiding an app also takes it off the home screen. */
    fun withHidden(key: AppKey, hide: Boolean): LauncherSettings =
        if (hide) copy(hidden = hidden + key, favourites = favourites - key) else copy(hidden = hidden - key)

    /** A blank name restores the app's own name. */
    fun withName(key: AppKey, name: String): LauncherSettings {
        val clean = name.replace(Regex("\\s+"), " ").trim()
        return copy(renames = if (clean.isEmpty()) renames - key else renames + (key to clean))
    }
}

/** The installed apps with the user's choices applied. */
data class AppLists(
    val visible: List<AppEntry> = emptyList(),
    val favourites: List<AppEntry> = emptyList(),
    val hidden: List<AppEntry> = emptyList(),
)

fun List<AppEntry>.applySettings(settings: LauncherSettings): AppLists {
    val named = map { app -> settings.renames[app.key]?.let { app.copy(label = it) } ?: app }.sortedByLabel()
    val byKey = named.associateBy { it.key }
    val (hidden, visible) = named.partition { it.key in settings.hidden }
    return AppLists(visible, settings.favourites.mapNotNull { byKey[it] }, hidden)
}
