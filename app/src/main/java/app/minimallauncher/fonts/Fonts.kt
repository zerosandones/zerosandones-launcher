package app.minimallauncher.fonts

import android.content.Context
import android.graphics.Typeface
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Log
import app.minimallauncher.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream

/** A font to choose. [id] is what gets saved; the phone's own font has an empty one. */
data class FontOption(val id: String, val label: String, val typeface: Typeface, val imported: Boolean)

/** The fonts that come with Android, plus any font files the user has added. */
class Fonts(private val context: Context) {

    private val folder = File(context.filesDir, "fonts")
    private val builtIn = BUILT_IN.mapNotNull { (family, label) ->
        // Android quietly returns the default font for a family that this phone doesn't have.
        val typeface = Typeface.create(family, Typeface.NORMAL)
        if (family.isNotEmpty() && typeface == Typeface.DEFAULT) null else FontOption(family, context.getString(label), typeface, false)
    }
    private val _options = MutableStateFlow(load())

    val options: StateFlow<List<FontOption>> = _options.asStateFlow()

    /** Copies the font in, so it keeps working if the original is deleted. Returns its id, or null if it isn't a usable font. */
    suspend fun import(uri: Uri): String? = withContext(Dispatchers.IO) {
        folder.mkdirs()
        val temp = File(folder, "import$TEMP")
        try {
            context.contentResolver.openInputStream(uri)?.use { input ->
                temp.outputStream().use { output -> input.copyAtMost(output, MAX_BYTES) }
            } ?: return@withContext null
            if (read(temp) == null) return@withContext null
            val file = File(folder, fontFileName(displayName(uri)))
            if (!temp.renameTo(file)) return@withContext null
            _options.value = load()
            PREFIX + file.name
        } catch (e: IOException) {
            Log.w(TAG, "Can't import the font", e)
            null
        } catch (e: SecurityException) {
            Log.w(TAG, "Can't import the font", e)
            null
        } finally {
            temp.delete()
        }
    }

    suspend fun remove(option: FontOption) = withContext(Dispatchers.IO) {
        if (option.imported) File(folder, option.id.removePrefix(PREFIX)).delete()
        _options.value = load()
    }

    private fun load(): List<FontOption> = builtIn + folder.listFiles().orEmpty()
        .filter { !it.name.endsWith(TEMP) }
        .sortedBy { it.name.lowercase() }
        .mapNotNull { file -> read(file)?.let { FontOption(PREFIX + file.name, file.nameWithoutExtension, it, true) } }

    /** Null if the file isn't a font. */
    private fun read(file: File): Typeface? = try {
        Typeface.Builder(file).build()
    } catch (e: RuntimeException) {
        Log.w(TAG, "Can't read ${file.name}", e)
        null
    }

    private fun displayName(uri: Uri): String? =
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { if (it.moveToFirst()) it.getString(0) else null }

    private companion object {
        const val TAG = "Fonts"
        const val PREFIX = "file:"
        const val TEMP = ".tmp"
        const val MAX_BYTES = 40L * 1024 * 1024
        val BUILT_IN = listOf(
            "" to R.string.font_phone,
            "sans-serif-light" to R.string.font_light,
            "sans-serif-condensed" to R.string.font_condensed,
            "serif" to R.string.font_serif,
            "monospace" to R.string.font_monospace,
            "casual" to R.string.font_casual,
            "cursive" to R.string.font_cursive,
        )
    }
}

/** The name comes from another app, so nothing in it may lead outside the fonts folder. */
fun fontFileName(displayName: String?): String {
    val name = displayName.orEmpty().substringAfterLast('/').replace(Regex("""[^\p{L}\p{N} ._()\[\],-]"""), "")
    val extension = name.substringAfterLast('.', "").lowercase().takeIf { it in setOf("ttf", "otf", "ttc") } ?: "ttf"
    val base = name.substringBeforeLast('.').trim(' ', '.').take(60).ifBlank { "Font" }
    return "$base.$extension"
}

private fun InputStream.copyAtMost(output: OutputStream, limit: Long) {
    val buffer = ByteArray(64 * 1024)
    var total = 0L
    while (true) {
        val count = read(buffer)
        if (count < 0) return
        total += count
        if (total > limit) throw IOException("The file is too large")
        output.write(buffer, 0, count)
    }
}
