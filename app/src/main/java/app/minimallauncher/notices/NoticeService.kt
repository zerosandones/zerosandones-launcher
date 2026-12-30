package app.minimallauncher.notices

import android.app.ActivityOptions
import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.os.Build
import android.os.Bundle
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Passes Claude's notifications to the home screen. Android sends this every app's notifications;
 * all others are dropped unread, and nothing is saved.
 */
class NoticeService : NotificationListenerService() {

    override fun onListenerConnected() {
        instance = this
        reload()
    }

    override fun onListenerDisconnected() = clear()

    override fun onDestroy() {
        clear()
        super.onDestroy()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        if (sbn.packageName == CLAUDE_PACKAGE) reload()
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification) {
        if (sbn.packageName == CLAUDE_PACKAGE) reload()
    }

    private fun claudes(): List<StatusBarNotification> = try {
        activeNotifications.orEmpty().filter { it.packageName == CLAUDE_PACKAGE }
    } catch (e: RuntimeException) { // Access can be withdrawn at any moment.
        Log.w(TAG, "Can't read notifications", e)
        emptyList()
    }

    private fun reload() {
        _notices.value = claudes().map { it.toNotice() }.worthShowing()
    }

    private fun clear() {
        if (instance === this) instance = null
        _notices.value = emptyList()
    }

    private fun StatusBarNotification.toNotice(): Notice {
        val extras = notification.extras
        fun text(name: String) = extras.getCharSequence(name)?.toString().orEmpty().trim()
        return Notice(
            key = key,
            title = text(Notification.EXTRA_TITLE),
            text = text(Notification.EXTRA_TEXT),
            time = postTime,
            channel = notification.channelId.orEmpty(),
            isGroupSummary = notification.flags and Notification.FLAG_GROUP_SUMMARY != 0,
            canDismiss = isClearable,
        )
    }

    companion object {
        private const val TAG = "NoticeService"
        private var instance: NoticeService? = null
        private val _notices = MutableStateFlow<List<Notice>>(emptyList())

        /** Empty without permission. */
        val notices: StateFlow<List<Notice>> = _notices.asStateFlow()

        fun component(context: Context) = ComponentName(context, NoticeService::class.java)

        fun isAllowed(context: Context): Boolean = context.getSystemService(NotificationManager::class.java)
            .isNotificationListenerAccessGranted(component(context))

        /** Does what tapping the notification itself would do. False if it has gone. */
        fun open(context: Context, notice: Notice): Boolean {
            val service = instance ?: return false
            val notification = service.claudes().firstOrNull { it.key == notice.key }?.notification ?: return false
            val intent = notification.contentIntent ?: return false
            return try {
                intent.send(context, 0, null, null, null, null, startOptions())
                if (notification.flags and Notification.FLAG_AUTO_CANCEL != 0) dismiss(notice)
                true
            } catch (e: PendingIntent.CanceledException) {
                Log.w(TAG, "The notification no longer opens anything", e)
                false
            }
        }

        fun dismiss(notice: Notice) {
            instance?.cancelNotification(notice.key)
        }

        /** Since Android 14, the sender has to say that the other app may open a screen. */
        @Suppress("DEPRECATION") // The replacement needs Android 16.
        private fun startOptions(): Bundle? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ActivityOptions.makeBasic()
                .setPendingIntentBackgroundActivityStartMode(ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED)
                .toBundle()
        } else {
            null
        }
    }
}
