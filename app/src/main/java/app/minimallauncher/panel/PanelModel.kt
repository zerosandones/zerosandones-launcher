package app.minimallauncher.panel

import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

data class PanelSettings(
    val enabled: Boolean = false,
    /** Blank for no weather. */
    val place: String = "",
    val headlines: Boolean = true,
    /** Blank for the main world news. */
    val topics: String = "",
    /** What the on-device model writes. Blank for nothing. */
    val request: String = DEFAULT_REQUEST,
)

const val DEFAULT_REQUEST = "One friendly sentence suggesting something for today that suits the weather."

data class Headline(val title: String, val url: String)

enum class PanelError(
    /** False if trying again soon won't help. */
    val retry: Boolean = true,
) {
    OFFLINE,
    PLACE_NOT_FOUND(retry = false),
    MODEL_UNSUPPORTED(retry = false),
    MODEL_NOT_DOWNLOADED(retry = false),
    MODEL_DOWNLOADING,
    MODEL_BUSY,
    MODEL_FAILED,
}

data class PanelState(
    val weather: String = "",
    val headlines: List<Headline> = emptyList(),
    val text: String = "",
    /** When everything was last refreshed, or 0 if never. */
    val updatedAt: Long = 0,
    val attemptedAt: Long = 0,
    val error: PanelError? = null,
)

/** Hours of the day after which the panel should be refreshed. */
private val refreshHours = listOf(7, 12, 18)
private const val RETRY_AFTER_MS = 30 * 60 * 1000L

/** True once per refresh hour, and no more than every half hour while refreshes are failing. */
fun PanelState.isDue(now: ZonedDateTime): Boolean {
    val nowMs = now.toInstant().toEpochMilli()
    if (attemptedAt in (nowMs - RETRY_AFTER_MS + 1)..nowMs) return false
    val slots = refreshHours.map { now.toLocalDate().atTime(it, 0).atZone(now.zone) }
    val latest = slots.lastOrNull { it <= now } ?: slots.last().minusDays(1)
    return updatedAt < latest.toInstant().toEpochMilli()
}

/** Everything the model needs goes in the prompt: it can't look anything up. */
fun panelPrompt(request: String, weather: String, now: ZonedDateTime, locale: Locale): String = buildString {
    appendLine("You write a short note for the home screen of a phone.")
    appendLine("Reply with the note only: plain text, at most 40 words, no greeting, no Markdown.")
    appendLine("Write in ${locale.getDisplayLanguage(Locale.ENGLISH)}.")
    appendLine("You have no internet access. Don't state news or other current facts beyond those given here.")
    appendLine()
    appendLine("Now: ${now.format(DateTimeFormatter.ofPattern("EEEE d MMMM yyyy, HH:mm", Locale.ENGLISH))}")
    if (weather.isNotBlank()) appendLine("Today's weather: $weather")
    appendLine()
    append("The note should be: ${request.trim()}")
}

/** Small models sometimes add Markdown or quote marks despite the instructions. */
fun cleanNote(text: String): String = text
    .replace(Regex("""\*\*|__|`"""), "")
    .replace(Regex("""(?m)^\s*(#+|[*•-])\s+"""), "")
    .trim()
    .let { if (it.length > 1 && it.first() in "\"“" && it.last() in "\"”") it.substring(1, it.length - 1).trim() else it }
