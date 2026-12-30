package app.minimallauncher.background

import android.annotation.SuppressLint
import android.content.ContentResolver
import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.util.Log
import androidx.core.graphics.scale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import kotlin.math.max
import kotlin.math.roundToInt

/** [isLight] says whether dark text is easier to read on it. */
class Picture(val bitmap: Bitmap, val isLight: Boolean)

/**
 * The launcher's own background picture. It is drawn over the phone's wallpaper, which is never
 * changed, so removing the picture brings the wallpaper back.
 */
class Background private constructor(private val context: Context) {

    private val file = File(context.filesDir, "background.jpg")
    private val _picture = MutableStateFlow<Picture?>(null)

    /** Null if there is none, or until it has been read. */
    val picture: StateFlow<Picture?> = _picture.asStateFlow()

    init {
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            if (file.exists()) _picture.compareAndSet(null, decode(ImageDecoder.createSource(file)))
        }
    }

    /** Null if it isn't a picture this phone can read. */
    suspend fun read(uri: Uri): Picture? = withContext(Dispatchers.IO) {
        // Other apps can send an address, so never follow one that points at a plain file.
        if (uri.scheme != ContentResolver.SCHEME_CONTENT) return@withContext null
        decode(ImageDecoder.createSource(context.contentResolver, uri))
    }

    suspend fun set(picture: Picture): Boolean = withContext(Dispatchers.IO) {
        val temp = File(context.filesDir, "background.tmp")
        try {
            val written = temp.outputStream().use { picture.bitmap.compress(Bitmap.CompressFormat.JPEG, 95, it) }
            (written && temp.renameTo(file)).also { if (it) _picture.value = picture }
        } catch (e: IOException) {
            Log.w(TAG, "Can't save the picture", e)
            false
        } finally {
            temp.delete()
        }
    }

    suspend fun remove() = withContext(Dispatchers.IO) {
        file.delete()
        _picture.value = null
    }

    private fun decode(source: ImageDecoder.Source): Picture? = try {
        val screen = context.resources.displayMetrics.let { max(it.widthPixels, it.heightPixels) }
        val bitmap = ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE // So that its brightness can be measured.
            val shrink = screen * 1.2f / max(info.size.width, info.size.height)
            if (shrink < 1) {
                decoder.setTargetSize(
                    (info.size.width * shrink).roundToInt().coerceAtLeast(1),
                    (info.size.height * shrink).roundToInt().coerceAtLeast(1),
                )
            }
        }
        val small = bitmap.scale(16, 16)
        val pixels = IntArray(16 * 16).also { small.getPixels(it, 0, 16, 0, 0, 16, 16) }
        Picture(bitmap, isLight(pixels))
    } catch (e: IOException) {
        Log.w(TAG, "Can't read the picture", e)
        null
    } catch (e: RuntimeException) { // Such as no longer having permission.
        Log.w(TAG, "Can't read the picture", e)
        null
    }

    companion object {
        private const val TAG = "Background"

        @SuppressLint("StaticFieldLeak") // Holds only the application context.
        @Volatile
        private var instance: Background? = null

        fun get(context: Context): Background = instance ?: synchronized(this) {
            instance ?: Background(context.applicationContext).also { instance = it }
        }
    }
}

/** Average brightness as the eye sees it, from 0xAARRGGBB colours. */
fun isLight(pixels: IntArray): Boolean = pixels.map { pixel ->
    0.299 * (pixel shr 16 and 0xFF) + 0.587 * (pixel shr 8 and 0xFF) + 0.114 * (pixel and 0xFF)
}.average() > 150

/** What to ask an AI app for. */
fun picturePrompt(description: String): String =
    "Create an image: ${description.trim().trimEnd('.')}. It is a phone wallpaper, so make it tall (9:16), " +
        "with no text, and keep it simple enough for text to be readable on top."

/** Reads "#A1B2C3" or "a1b2c3" as an opaque colour. */
fun parseColour(text: String): Int? = text.trim().removePrefix("#")
    .takeIf { it.matches(Regex("[0-9a-fA-F]{6}")) }?.let { it.toInt(16) or (0xFF shl 24) }
