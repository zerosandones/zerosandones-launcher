package app.minimallauncher.notices

const val CLAUDE_PACKAGE = "com.anthropic.claude"

/** One of Claude's notifications. */
data class Notice(
    /** Android's own id for it. */
    val key: String,
    val title: String,
    val text: String,
    val time: Long,
    val channel: String = "",
    val isGroupSummary: Boolean = false,
    /** False for ones that Claude keeps up while something is running. */
    val canDismiss: Boolean = true,
)

/** Promotions, and controls for sound that is playing. */
private val ignoredChannels = setOf("marketing", "tts_playback_notification_channel", "voice_mode_notification_channel_v2")

/** Newest first, without ones that say nothing useful on the home screen. */
fun List<Notice>.worthShowing(): List<Notice> =
    filter { !it.isGroupSummary && it.channel !in ignoredChannels && (it.title.isNotBlank() || it.text.isNotBlank()) }
        .sortedByDescending { it.time }
