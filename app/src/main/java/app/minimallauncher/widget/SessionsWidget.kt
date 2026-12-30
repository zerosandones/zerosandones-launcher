package app.minimallauncher.widget

import android.app.Activity
import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.util.Log
import android.view.ViewGroup
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.edit
import app.minimallauncher.notices.CLAUDE_PACKAGE

/** A widget that is ready to show. */
data class PlacedWidget(val id: Int, val info: AppWidgetProviderInfo)

/**
 * Shows the Claude app's own "Code sessions" widget. Android first asks the user to let the launcher
 * use the widget, and the widget may then have a setup screen of its own.
 */
class SessionsWidget(context: Context) {

    private val context = context.applicationContext
    private val manager = AppWidgetManager.getInstance(context)
    private val host = AppWidgetHost(this.context, HOST_ID)
    private val prefs = context.getSharedPreferences("sessions_widget", Context.MODE_PRIVATE)
    private var pending = NONE

    /** Null when turned off, or when Claude has been uninstalled. */
    var placed by mutableStateOf<PlacedWidget?>(null)
        private set

    /** False if the Claude app is missing or doesn't have this widget. */
    var isAvailable by mutableStateOf(false)
        private set

    fun start() {
        refresh()
        try {
            host.startListening()
        } catch (e: RuntimeException) { // Android throws this if a widget has sent too much at once.
            Log.w(TAG, "Can't update widgets", e)
        }
    }

    fun stop() = host.stopListening()

    fun refresh() {
        isAvailable = provider() != null
        val id = prefs.getInt(ID, NONE)
        val info = if (id == NONE) null else manager.getAppWidgetInfo(id)
        placed = when {
            info == null -> null
            placed?.id == id -> placed // Already on screen, and Android keeps it up to date.
            else -> PlacedWidget(id, info)
        }
    }

    /** Returns a request for permission if Android needs one. Pass its result to [onPermission]. */
    fun add(activity: Activity): Intent? {
        val provider = provider() ?: return null
        cancel()
        pending = host.allocateAppWidgetId()
        if (manager.bindAppWidgetIdIfAllowed(pending, provider.provider)) {
            setUp(activity)
            return null
        }
        return Intent(AppWidgetManager.ACTION_APPWIDGET_BIND)
            .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, pending)
            .putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, provider.provider)
    }

    fun onPermission(activity: Activity, allowed: Boolean) {
        if (allowed && pending != NONE) setUp(activity) else cancel()
    }

    /** The result of the widget's own setup screen, if it had one. */
    fun onSetUp(finished: Boolean) = if (finished) finish() else cancel()

    fun remove() {
        val id = prefs.getInt(ID, NONE)
        prefs.edit { remove(ID) }
        if (id != NONE) host.deleteAppWidgetId(id)
        refresh()
    }

    fun createView(activity: Context, widget: PlacedWidget): AppWidgetHostView =
        host.createView(activity, widget.id, widget.info)

    private fun setUp(activity: Activity) {
        val info = manager.getAppWidgetInfo(pending) ?: return cancel()
        val optional = AppWidgetProviderInfo.WIDGET_FEATURE_CONFIGURATION_OPTIONAL or AppWidgetProviderInfo.WIDGET_FEATURE_RECONFIGURABLE
        if (info.configure == null || info.widgetFeatures and optional == optional) return finish()
        try {
            host.startAppWidgetConfigureActivityForResult(activity, pending, 0, SET_UP_REQUEST, null)
        } catch (e: ActivityNotFoundException) {
            Log.w(TAG, "The widget's setup screen is missing", e)
            cancel()
        }
    }

    private fun finish() {
        if (pending == NONE) return
        val old = prefs.getInt(ID, NONE)
        prefs.edit { putInt(ID, pending) }
        pending = NONE
        if (old != NONE) host.deleteAppWidgetId(old)
        refresh()
    }

    private fun cancel() {
        if (pending != NONE) host.deleteAppWidgetId(pending)
        pending = NONE
    }

    private fun provider(): AppWidgetProviderInfo? = manager.getInstalledProvidersForPackage(CLAUDE_PACKAGE, null)
        .firstOrNull { it.provider.className.endsWith(".CodeSessionsWidgetReceiver") }

    companion object {
        const val SET_UP_REQUEST = 7001
        private const val TAG = "SessionsWidget"
        private const val HOST_ID = 1
        private const val ID = "id"
        private const val NONE = AppWidgetManager.INVALID_APPWIDGET_ID
    }
}

/** True if the view under a touch at ([x], [y]) is a list that has more to scroll to. */
fun ViewGroup.canScrollAt(x: Float, y: Float): Boolean = (childCount - 1 downTo 0).map(::getChildAt).any { child ->
    val childX = x + scrollX - child.left
    val childY = y + scrollY - child.top
    child.isShown && childX >= 0 && childY >= 0 && childX < child.width && childY < child.height &&
        (child.canScrollVertically(1) || child.canScrollVertically(-1) || (child is ViewGroup && child.canScrollAt(childX, childY)))
}
