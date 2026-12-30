package app.minimallauncher.ui

import android.content.Context
import android.os.Bundle
import android.util.SizeF
import android.view.MotionEvent
import android.widget.FrameLayout
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import app.minimallauncher.widget.PlacedWidget
import app.minimallauncher.widget.SessionsWidget
import app.minimallauncher.widget.canScrollAt

@Composable
fun WidgetView(widgets: SessionsWidget, widget: PlacedWidget) = key(widget) {
    val context = LocalContext.current
    val smallest = with(LocalDensity.current) { widget.info.minResizeHeight.toDp() }
    val height = 200.dp.coerceAtLeast(smallest)
    val view = remember { widgets.createView(context, widget).apply { setPadding(0, 0, 0, 0) } }
    BoxWithConstraints(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 16.dp)) {
        // The widget chooses its layout from the size it is told.
        val size = SizeF(maxWidth.value, height.value)
        LaunchedEffect(size) { view.updateAppWidgetSize(Bundle(), listOf(size)) }
        AndroidView(factory = { WidgetFrame(it).apply { addView(view) } }, modifier = Modifier.fillMaxWidth().height(height))
    }
}

/** Lets a list in the widget scroll. Elsewhere, swipes still open the app list. */
private class WidgetFrame(context: Context) : FrameLayout(context) {
    override fun onInterceptTouchEvent(event: MotionEvent): Boolean {
        if (event.actionMasked == MotionEvent.ACTION_DOWN && canScrollAt(event.x, event.y)) {
            parent?.requestDisallowInterceptTouchEvent(true)
        }
        return false
    }
}
