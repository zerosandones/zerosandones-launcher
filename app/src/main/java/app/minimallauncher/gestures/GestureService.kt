package app.minimallauncher.gestures

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent

/**
 * Opens the notification shade and locks the screen. Android only lets an accessibility service do
 * these two things. It subscribes to no events and cannot read window content (see
 * res/xml/gesture_service.xml).
 */
class GestureService : AccessibilityService() {

    override fun onServiceConnected() {
        instance = this
    }

    override fun onDestroy() {
        if (instance === this) instance = null
        super.onDestroy()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit

    override fun onInterrupt() = Unit

    companion object {
        // Set only while the system has the service running; cleared in onDestroy.
        private var instance: GestureService? = null

        val isRunning: Boolean get() = instance != null

        /** Both return false if the service is turned off. */
        fun openNotifications(): Boolean = perform(GLOBAL_ACTION_NOTIFICATIONS)

        fun lockScreen(): Boolean = perform(GLOBAL_ACTION_LOCK_SCREEN)

        private fun perform(action: Int) = instance?.performGlobalAction(action) ?: false
    }
}
