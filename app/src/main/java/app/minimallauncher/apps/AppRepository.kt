package app.minimallauncher.apps

import android.content.ActivityNotFoundException
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ApplicationInfo
import android.content.pm.LauncherActivityInfo
import android.content.pm.LauncherApps
import android.graphics.Rect
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.os.UserHandle
import android.os.UserManager
import android.util.Log
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map

/** Lists, launches and watches the apps installed in the user's profiles. */
class AppRepository(private val context: Context) {

    private val launcherApps = context.getSystemService(LauncherApps::class.java)
    private val userManager = context.getSystemService(UserManager::class.java)

    /** The current apps, re-read whenever something is installed, removed, changed or suspended. */
    val apps: Flow<List<AppEntry>> = changes().conflate().map { loadApps() }.flowOn(Dispatchers.IO)

    /** Returns false if the app could not be opened, for example because it was just removed. */
    fun launch(key: AppKey, sourceBounds: Rect? = null): Boolean = withUser(key) { user ->
        launcherApps.startMainActivity(key.component(), user, sourceBounds, null)
    }

    fun openAppInfo(key: AppKey): Boolean = withUser(key) { user ->
        launcherApps.startAppDetailsActivity(key.component(), user, null, null)
    }

    /** Opens the system's uninstall confirmation. */
    fun requestUninstall(key: AppKey): Boolean = withUser(key) { user ->
        context.startActivity(
            Intent(Intent.ACTION_DELETE, Uri.fromParts("package", key.packageName, null))
                .putExtra(Intent.EXTRA_USER, user)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    }

    private fun withUser(key: AppKey, action: (UserHandle) -> Unit): Boolean {
        val user = userManager.getUserForSerialNumber(key.userSerial) ?: return false
        return try {
            action(user)
            true
        } catch (e: ActivityNotFoundException) {
            Log.w(TAG, "Not found: $key", e)
            false
        } catch (e: SecurityException) {
            Log.w(TAG, "Not allowed: $key", e)
            false
        }
    }

    private fun loadApps(): List<AppEntry> = launcherApps.profiles.flatMap { user ->
        val serial = userManager.getSerialNumberForUser(user)
        launcherApps.getActivityList(null, user)
            .filter { it.componentName.packageName != context.packageName }
            .map { it.toEntry(serial, isWork = user != Process.myUserHandle()) }
    }

    private fun LauncherActivityInfo.toEntry(serial: Long, isWork: Boolean) = AppEntry(
        key = AppKey(componentName.packageName, componentName.className, serial),
        label = label.toString().trim().ifEmpty { componentName.packageName },
        isWork = isWork,
        isSuspended = applicationInfo.flags and ApplicationInfo.FLAG_SUSPENDED != 0,
        canUninstall = applicationInfo.flags and ApplicationInfo.FLAG_SYSTEM == 0,
    )

    private fun changes(): Flow<Unit> = callbackFlow {
        val callback = object : LauncherApps.Callback() {
            override fun onPackageAdded(packageName: String, user: UserHandle) = notifyChanged()
            override fun onPackageRemoved(packageName: String, user: UserHandle) = notifyChanged()
            override fun onPackageChanged(packageName: String, user: UserHandle) = notifyChanged()
            override fun onPackagesAvailable(names: Array<String>, user: UserHandle, replacing: Boolean) =
                notifyChanged()
            override fun onPackagesUnavailable(names: Array<String>, user: UserHandle, replacing: Boolean) =
                notifyChanged()
            override fun onPackagesSuspended(names: Array<String>, user: UserHandle) = notifyChanged()
            override fun onPackagesUnsuspended(names: Array<String>, user: UserHandle) = notifyChanged()

            private fun notifyChanged() {
                trySend(Unit)
            }
        }
        // LauncherApps does not report profiles being added or paused, or the language changing.
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                trySend(Unit)
            }
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_MANAGED_PROFILE_ADDED)
            addAction(Intent.ACTION_MANAGED_PROFILE_REMOVED)
            addAction(Intent.ACTION_MANAGED_PROFILE_AVAILABLE)
            addAction(Intent.ACTION_MANAGED_PROFILE_UNAVAILABLE)
            addAction(Intent.ACTION_LOCALE_CHANGED)
        }
        launcherApps.registerCallback(callback, Handler(Looper.getMainLooper()))
        ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        trySend(Unit)
        awaitClose {
            launcherApps.unregisterCallback(callback)
            context.unregisterReceiver(receiver)
        }
    }

    private companion object {
        const val TAG = "AppRepository"
    }
}

fun AppKey.component() = ComponentName(packageName, className)
