package app.minimallauncher.apps

import java.text.Collator
import java.text.Normalizer

/**
 * Identifies one launchable activity in one user profile. A package can have several launchable
 * activities, and the same app can exist in both the personal and work profiles.
 */
data class AppKey(val packageName: String, val className: String, val userSerial: Long) {

    /** Stable text form, used when saving choices. */
    fun encode(): String = "$userSerial/$packageName/$className"

    companion object {
        fun decode(text: String): AppKey? {
            val parts = text.split('/')
            if (parts.size != 3 || parts[1].isEmpty() || parts[2].isEmpty()) return null
            return AppKey(parts[1], parts[2], parts[0].toLongOrNull() ?: return null)
        }
    }
}

data class AppEntry(
    val key: AppKey,
    val label: String,
    val isWork: Boolean = false,
    val isSuspended: Boolean = false,
    val canUninstall: Boolean = false,
    /** The app's own name, which differs from [label] once the user renames it. */
    val originalLabel: String = label,
)

private val combiningMarks = Regex("\\p{Mn}+")

private fun String.searchable(): String =
    Normalizer.normalize(this, Normalizer.Form.NFD).replace(combiningMarks, "").lowercase()

/** Alphabetical for the current locale, with a stable order for apps that share a name. */
fun List<AppEntry>.sortedByLabel(): List<AppEntry> {
    val collator = Collator.getInstance().apply { strength = Collator.SECONDARY }
    return sortedWith(
        Comparator<AppEntry> { a, b -> collator.compare(a.label, b.label) }
            .thenBy { it.isWork }
            .thenBy { it.key.encode() },
    )
}

/**
 * Filters by [query], ignoring case and accents. Names that start with the query come first, then
 * names with a later word that starts with it, then names that contain it anywhere.
 */
fun List<AppEntry>.search(query: String): List<AppEntry> {
    val needle = query.trim().searchable()
    if (needle.isEmpty()) return this
    return mapNotNull { app ->
        val label = app.label.searchable()
        val rank = when {
            label.startsWith(needle) -> 0
            label.contains(" $needle") -> 1
            label.contains(needle) -> 2
            else -> return@mapNotNull null
        }
        rank to app
    }.sortedBy { it.first }.map { it.second }
}
