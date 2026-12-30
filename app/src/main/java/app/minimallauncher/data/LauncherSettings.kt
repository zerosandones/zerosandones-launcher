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

/** How many apps fit in the toolbar at the bottom of the home screen. */
const val TOOLBAR_SIZE = 5

data class LauncherSettings(
    /** In the order shown on the home screen. */
    val favourites: List<AppKey> = emptyList(),
    /** From left to right. */
    val toolbar: List<AppKey> = emptyList(),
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
    fun withFavouriteMoved(key: AppKey, up: Boolean, shown: Set<AppKey>): LauncherSettings =
        copy(favourites = favourites.moved(key, up, shown))

    /** Like [withFavouriteMoved], for the toolbar. */
    fun withToolbarMoved(key: AppKey, left: Boolean, shown: Set<AppKey>): LauncherSettings =
        copy(toolbar = toolbar.moved(key, left, shown))

    /** Does nothing if the toolbar is full of apps in [shown]. Others, such as uninstalled ones, make way. */
    fun withInToolbar(key: AppKey, add: Boolean, shown: Set<AppKey>): LauncherSettings {
        if (!add) return copy(toolbar = toolbar - key)
        if (key in toolbar) return this
        val kept = if (toolbar.size < TOOLBAR_SIZE) toolbar else toolbar.filter { it in shown }
        return if (kept.size < TOOLBAR_SIZE) copy(toolbar = kept + key) else this
    }

    private fun List<AppKey>.moved(key: AppKey, back: Boolean, shown: Set<AppKey>): List<AppKey> {
        val from = indexOf(key)
        if (from < 0) return this
        val candidates = if (back) (from - 1 downTo 0) else (from + 1..lastIndex)
        val to = candidates.firstOrNull { this[it] in shown } ?: return this
        return toMutableList().apply { add(to, removeAt(from)) }
    }

    /** Hiding an app also takes it off the home screen. */
    fun withHidden(key: AppKey, hide: Boolean): LauncherSettings = if (hide) {
        copy(hidden = hidden + key, favourites = favourites - key, toolbar = toolbar - key)
    } else {
        copy(hidden = hidden - key)
    }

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
    val toolbar: List<AppEntry> = emptyList(),
)

fun List<AppEntry>.applySettings(settings: LauncherSettings): AppLists {
    val named = map { app -> settings.renames[app.key]?.let { app.copy(label = it) } ?: app }.sortedByLabel()
    val byKey = named.associateBy { it.key }
    val (hidden, visible) = named.partition { it.key in settings.hidden }
    return AppLists(
        visible = visible,
        favourites = settings.favourites.mapNotNull { byKey[it] },
        hidden = hidden,
        toolbar = settings.toolbar.mapNotNull { byKey[it] }.take(TOOLBAR_SIZE),
    )
}
