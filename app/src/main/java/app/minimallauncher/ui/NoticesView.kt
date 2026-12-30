package app.minimallauncher.ui

import android.text.format.DateUtils
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.minimallauncher.R
import app.minimallauncher.notices.Notice

private const val MAX_SHOWN = 3

/** Claude's notifications on the home screen. Tap opens one in Claude. */
@Composable
fun NoticesView(notices: List<Notice>, onOpen: (Notice) -> Unit, onDismiss: (Notice) -> Unit, onOpenAll: () -> Unit) {
    if (notices.isEmpty()) return
    val look = LocalHomeLook.current
    Column(Modifier.fillMaxWidth().padding(bottom = 16.dp)) {
        notices.take(MAX_SHOWN).forEach { notice -> key(notice.key) { NoticeRow(notice, { onOpen(notice) }, { onDismiss(notice) }) } }
        val more = notices.size - MAX_SHOWN
        if (more > 0) {
            Text(
                pluralStringResource(R.plurals.notices_more, more, more),
                color = look.faint,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.fillMaxWidth().clickable(onClick = onOpenAll).padding(horizontal = 24.dp, vertical = 12.dp),
            )
        }
    }
}

@Composable
private fun NoticeRow(notice: Notice, onOpen: () -> Unit, onDismiss: () -> Unit) {
    val look = LocalHomeLook.current
    Row(Modifier.fillMaxWidth().clickable(onClick = onOpen).padding(start = 24.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(vertical = 8.dp)) {
            val title = notice.title.ifEmpty { stringResource(R.string.claude) }
            val time = DateUtils.formatDateTime(
                LocalContext.current,
                notice.time,
                DateUtils.FORMAT_SHOW_TIME or if (DateUtils.isToday(notice.time)) 0 else DateUtils.FORMAT_SHOW_WEEKDAY or DateUtils.FORMAT_ABBREV_WEEKDAY,
            )
            Text(title, color = look.text, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (notice.text.isNotEmpty()) {
                Text(notice.text, color = look.text, style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            Text(stringResource(R.string.notice_from, time), color = look.faint, style = MaterialTheme.typography.bodySmall)
        }
        if (notice.canDismiss) {
            val label = stringResource(R.string.notice_dismiss)
            TextButton(onDismiss, Modifier.semantics { contentDescription = label }) { Text("✕", color = look.faint) }
        }
    }
}
