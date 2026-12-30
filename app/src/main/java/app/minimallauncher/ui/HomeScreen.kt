package app.minimallauncher.ui

import android.widget.TextClock
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import app.minimallauncher.R
import app.minimallauncher.apps.AppEntry
import kotlin.math.abs

/** Darkens the wallpaper so white text stays readable on any picture. */
private val Scrim = Color.Black.copy(alpha = 0.4f)

@Composable
fun HomeScreen(
    favourites: List<AppEntry>,
    panel: @Composable () -> Unit,
    actions: AppActions,
    showSetDefault: Boolean,
    onSetDefault: () -> Unit,
    onOpenApps: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenNotifications: () -> Unit,
    onLock: () -> Unit,
) {
    val openApps by rememberUpdatedState(onOpenApps)
    val openSettings by rememberUpdatedState(onOpenSettings)
    val openNotifications by rememberUpdatedState(onOpenNotifications)
    val lock by rememberUpdatedState(onLock)

    Column(
        Modifier
            .fillMaxSize()
            .background(Scrim)
            .pointerInput(Unit) { detectTapGestures(onDoubleTap = { lock() }, onLongPress = { openSettings() }) }
            .pointerInput(Unit) {
                val threshold = 48.dp.toPx()
                var dragged = 0f
                var handled = false
                detectVerticalDragGestures(
                    onDragStart = {
                        dragged = 0f
                        handled = false
                    },
                ) { change, amount ->
                    change.consume()
                    dragged += amount
                    if (!handled && abs(dragged) > threshold) {
                        handled = true
                        if (dragged < 0) openApps() else openNotifications()
                    }
                }
            }
            .safeDrawingPadding()
            .padding(vertical = 24.dp),
    ) {
        Clock()
        // Scrolls only when the content doesn't fit, so swipes here normally still open the app list.
        val scroll = rememberScrollState()
        Column(
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.weight(1f).verticalScroll(scroll, enabled = scroll.maxValue > 0),
        ) {
            panel()
            favourites.forEach { app ->
                AppItem(
                    app = app,
                    isFavourite = true,
                    actions = actions,
                    style = MaterialTheme.typography.headlineSmall,
                    color = Color.White,
                    showMove = favourites.size > 1,
                )
            }
        }
        if (showSetDefault) {
            Button(onClick = onSetDefault, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                Text(stringResource(R.string.set_as_default))
            }
        }
        // Also reachable by swiping up; the button keeps it usable with TalkBack or a keyboard.
        TextButton(onClick = onOpenApps, modifier = Modifier.align(Alignment.CenterHorizontally)) {
            Text(stringResource(R.string.all_apps), color = Color.White)
        }
    }
}

/** TextClock follows the system's time zone and 12/24-hour setting by itself. */
@Composable
private fun ColumnScope.Clock() {
    val modifier = Modifier.padding(horizontal = 24.dp)
    val scale = LocalTextScale.current
    AndroidView(
        factory = { TextClock(it).apply { setTextColor(Color.White.toArgb()) } },
        update = { it.textSize = 64f * scale },
        modifier = modifier,
    )
    AndroidView(
        factory = {
            TextClock(it).apply {
                val pattern = android.text.format.DateFormat.getBestDateTimePattern(textLocale, "EEEEdMMMM")
                format12Hour = pattern
                format24Hour = pattern
                setTextColor(Color.White.toArgb())
            }
        },
        update = { it.textSize = 18f * scale },
        modifier = modifier,
    )
    Spacer(Modifier.height(24.dp))
}
