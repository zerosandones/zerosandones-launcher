package app.minimallauncher.ui

import android.graphics.Paint
import android.text.format.DateFormat
import android.util.TypedValue
import android.widget.TextClock
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import app.minimallauncher.R
import app.minimallauncher.apps.AppEntry
import kotlin.math.abs

@Composable
fun HomeScreen(
    favourites: List<AppEntry>,
    toolbar: List<AppEntry>,
    picture: ImageBitmap?,
    notices: @Composable () -> Unit,
    widget: @Composable () -> Unit,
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

    val look = LocalHomeLook.current
    if (picture != null) {
        Image(picture, contentDescription = null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
    }
    Column(
        Modifier
            .fillMaxSize()
            .background(look.tint)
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
            notices()
            widget()
            panel()
            favourites.forEach { app ->
                AppItem(
                    app = app,
                    isFavourite = true,
                    actions = actions,
                    style = MaterialTheme.typography.headlineSmall,
                    color = look.text,
                    toolbar = toolbar,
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
            Text(stringResource(R.string.all_apps), color = look.text)
        }
        if (toolbar.isNotEmpty()) Toolbar(toolbar, actions, Modifier.padding(top = 8.dp))
    }
}

/** TextClock follows the system's time zone and 12/24-hour setting by itself. */
@Composable
private fun Clock() {
    val context = LocalContext.current
    val typeface = LocalTypeface.current
    val colour = LocalHomeLook.current.text.toArgb()
    BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = 24.dp)) {
        val density = LocalDensity.current
        // A wide font or large text size must not push the time onto a second line.
        val size = with(density) { 64.sp.toPx() }.let { wanted ->
            val paint = Paint().apply {
                this.typeface = typeface
                textSize = wanted
            }
            val widest = if (DateFormat.is24HourFormat(context)) "00:00" else "00:00 PM"
            wanted * minOf(1f, constraints.maxWidth / (paint.measureText(widest) * 1.02f))
        }
        AndroidView(
            factory = {
                TextClock(it).apply {
                    maxLines = 1
                }
            },
            update = {
                it.typeface = typeface
                it.setTextColor(colour)
                it.setTextSize(TypedValue.COMPLEX_UNIT_PX, size)
            },
        )
    }
    val dateSize = with(LocalDensity.current) { 18.sp.toPx() }
    AndroidView(
        factory = {
            TextClock(it).apply {
                val pattern = DateFormat.getBestDateTimePattern(textLocale, "EEEEdMMMM")
                format12Hour = pattern
                format24Hour = pattern
            }
        },
        update = {
            it.typeface = typeface
            it.setTextColor(colour)
            it.setTextSize(TypedValue.COMPLEX_UNIT_PX, dateSize)
        },
        modifier = Modifier.padding(horizontal = 24.dp),
    )
    Spacer(Modifier.height(24.dp))
}
