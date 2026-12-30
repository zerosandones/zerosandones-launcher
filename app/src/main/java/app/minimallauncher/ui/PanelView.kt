package app.minimallauncher.ui

import android.text.format.DateUtils
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.minimallauncher.R
import app.minimallauncher.panel.Headline
import app.minimallauncher.panel.PanelError
import app.minimallauncher.panel.PanelState

private val Faint = Color.White.copy(alpha = 0.75f)

/** Tapping the weather or note refreshes the panel; tapping a headline opens it. */
@Composable
fun PanelView(state: PanelState, loading: Boolean, onRefresh: () -> Unit, onOpen: (Headline) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(bottom = 16.dp)) {
        Column(
            Modifier
                .fillMaxWidth()
                .clickable(enabled = !loading, onClickLabel = stringResource(R.string.panel_refresh), onClick = onRefresh)
                .padding(horizontal = 24.dp, vertical = 8.dp),
        ) {
            listOf(state.weather, state.text).filter { it.isNotEmpty() }.forEach {
                Text(it, Modifier.padding(bottom = 8.dp), color = Color.White, style = MaterialTheme.typography.bodyLarge)
            }
            Text(status(state, loading), color = Faint, style = MaterialTheme.typography.bodySmall)
        }
        state.headlines.forEach { headline ->
            Text(
                text = headline.title,
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth().clickable { onOpen(headline) }.padding(horizontal = 24.dp, vertical = 8.dp),
            )
        }
    }
}

@Composable
private fun status(state: PanelState, loading: Boolean): String {
    if (loading) return stringResource(R.string.panel_loading)
    val updated = if (state.updatedAt > 0) {
        val day = if (DateUtils.isToday(state.updatedAt)) 0 else DateUtils.FORMAT_SHOW_WEEKDAY
        val time = DateUtils.formatDateTime(LocalContext.current, state.updatedAt, DateUtils.FORMAT_SHOW_TIME or day)
        stringResource(R.string.panel_updated, time)
    } else {
        null
    }
    val error = state.error?.let { stringResource(it.message) }
    return listOfNotNull(error, updated).ifEmpty { listOf(stringResource(R.string.panel_empty)) }.joinToString("\n")
}

private val PanelError.message: Int
    get() = when (this) {
        PanelError.OFFLINE -> R.string.panel_error_offline
        PanelError.PLACE_NOT_FOUND -> R.string.panel_error_place
        PanelError.MODEL_UNSUPPORTED -> R.string.model_unsupported
        PanelError.MODEL_NOT_DOWNLOADED -> R.string.panel_error_download
        PanelError.MODEL_DOWNLOADING -> R.string.model_downloading
        PanelError.MODEL_BUSY -> R.string.panel_error_busy
        PanelError.MODEL_FAILED -> R.string.panel_error_model
    }
