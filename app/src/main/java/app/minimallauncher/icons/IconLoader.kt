package app.minimallauncher.icons

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.LauncherApps
import android.content.res.Resources
import android.graphics.drawable.Drawable
import android.os.UserManager
import android.util.Log
import android.util.LruCache
import android.util.Xml
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.content.res.ResourcesCompat
import androidx.core.graphics.drawable.toBitmap
import app.minimallauncher.apps.AppKey
import app.minimallauncher.apps.component
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

data class IconPack(val packageName: String, val label: String)

/** Loads app icons, from an icon pack where it has one and otherwise from the app itself. */
class IconLoader(private val context: Context) {

    private class LoadedPack(val packageName: String, val resources: Resources, val icons: Map<String, String>)

    private val launcherApps = context.getSystemService(LauncherApps::class.java)
    private val userManager = context.getSystemService(UserManager::class.java)
    private val cache = LruCache<Pair<AppKey, String?>, ImageBitmap>(MAX_ICONS)
    private val packLock = Mutex()
    private var loadedPack: LoadedPack? = null

    /** Changes whenever icons may be out of date. */
    var generation by mutableIntStateOf(0)
        private set

    /** Call when apps change: an update can bring a new icon, and icon packs are apps too. */
    suspend fun invalidate() = withContext(Dispatchers.Main) {
        packLock.withLock { loadedPack = null }
        cache.evictAll()
        generation++
    }

    fun cached(key: AppKey, pack: String?): ImageBitmap? = cache[key to pack]

    suspend fun load(key: AppKey, pack: String?, sizePx: Int): ImageBitmap? = withContext(Dispatchers.IO) {
        cached(key, pack) ?: (pack?.let { fromPack(key, it) } ?: fromApp(key))
            ?.toBitmap(sizePx, sizePx)?.asImageBitmap()
            ?.also { cache.put(key to pack, it) }
    }

    suspend fun installedPacks(): List<IconPack> = withContext(Dispatchers.IO) {
        val packageManager = context.packageManager
        PACK_ACTIONS
            .flatMap { packageManager.queryIntentActivities(Intent(it), 0) }
            .map { it.activityInfo.applicationInfo }
            .distinctBy { it.packageName }
            .map { IconPack(it.packageName, it.loadLabel(packageManager).toString()) }
            .sortedBy { it.label.lowercase() }
    }

    private fun fromApp(key: AppKey): Drawable? {
        val user = userManager.getUserForSerialNumber(key.userSerial) ?: return null
        return try {
            launcherApps.resolveActivity(Intent().setComponent(key.component()), user)?.getBadgedIcon(0)
        } catch (e: SecurityException) {
            Log.w(TAG, "No icon for $key", e)
            null
        }
    }

    @SuppressLint("DiscouragedApi") // Packs refer to their drawables by name, so there is no ID to use.
    private suspend fun fromPack(key: AppKey, packageName: String): Drawable? {
        val pack = packLock.withLock {
            loadedPack?.takeIf { it.packageName == packageName } ?: openPack(packageName).also { loadedPack = it }
        }
        val name = pack.icons["${key.packageName}/${key.className}"] ?: return null
        return try {
            val id = pack.resources.getIdentifier(name, "drawable", packageName)
            if (id == 0) null else ResourcesCompat.getDrawable(pack.resources, id, null)
        } catch (e: Resources.NotFoundException) {
            Log.w(TAG, "Broken icon $name in $packageName", e)
            null
        }
    }

    /** A pack that is missing or unreadable becomes an empty one, so every app keeps its own icon. */
    @SuppressLint("DiscouragedApi")
    private fun openPack(packageName: String): LoadedPack = try {
        val resources = context.packageManager.getResourcesForApplication(packageName)
        val id = resources.getIdentifier("appfilter", "xml", packageName)
        val icons = if (id != 0) {
            resources.getXml(id).use(::parseAppFilter)
        } else {
            resources.assets.open("appfilter.xml").use { stream ->
                parseAppFilter(Xml.newPullParser().apply { setInput(stream, null) })
            }
        }
        LoadedPack(packageName, resources, icons)
    } catch (e: Exception) {
        Log.w(TAG, "Cannot read icon pack $packageName", e)
        LoadedPack(packageName, context.resources, emptyMap())
    }

    private companion object {
        const val TAG = "IconLoader"
        const val MAX_ICONS = 400
        val PACK_ACTIONS = listOf("org.adw.launcher.THEMES", "com.novalauncher.THEME")
    }
}
