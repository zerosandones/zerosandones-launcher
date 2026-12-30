package app.minimallauncher.panel

import android.util.Log
import com.google.mlkit.genai.common.DownloadStatus
import com.google.mlkit.genai.common.FeatureStatus
import com.google.mlkit.genai.common.GenAiException
import com.google.mlkit.genai.prompt.Generation
import com.google.mlkit.genai.prompt.TextPart
import com.google.mlkit.genai.prompt.generateContentRequest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.takeWhile

class PanelException(val error: PanelError, cause: Throwable? = null) : Exception(error.name, cause)

enum class ModelStatus { READY, DOWNLOADABLE, DOWNLOADING, UNSUPPORTED }

/**
 * Gemini Nano, which Android runs and shares between apps. Prompts stay on the phone. Android only
 * allows it while the launcher is on screen, and limits how much each app uses it.
 *
 * Every failure is caught here: a crash would leave the phone without a home screen.
 */
class LocalModel {

    private val model by lazy { Generation.getClient() }

    suspend fun status(): ModelStatus = try {
        when (model.checkStatus()) {
            FeatureStatus.AVAILABLE -> ModelStatus.READY
            FeatureStatus.DOWNLOADABLE -> ModelStatus.DOWNLOADABLE
            FeatureStatus.DOWNLOADING -> ModelStatus.DOWNLOADING
            else -> ModelStatus.UNSUPPORTED
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.w(TAG, "Can't check the model", e)
        ModelStatus.UNSUPPORTED
    }

    /** Returns when the download ends. Android carries on with it if the launcher closes. */
    suspend fun download() {
        var failure: Throwable? = null
        model.download()
            .catch { failure = it }
            .onEach { if (it is DownloadStatus.DownloadFailed) failure = it.e }
            .takeWhile { it !is DownloadStatus.DownloadFailed && it !is DownloadStatus.DownloadCompleted }
            .collect()
        failure?.let { throw PanelException(PanelError.MODEL_FAILED, it) }
    }

    /** @throws PanelException if there is nothing to show. */
    suspend fun write(prompt: String): String {
        when (status()) {
            ModelStatus.READY -> Unit
            ModelStatus.DOWNLOADABLE -> throw PanelException(PanelError.MODEL_NOT_DOWNLOADED)
            ModelStatus.DOWNLOADING -> throw PanelException(PanelError.MODEL_DOWNLOADING)
            ModelStatus.UNSUPPORTED -> throw PanelException(PanelError.MODEL_UNSUPPORTED)
        }
        val request = generateContentRequest(TextPart(prompt)) { maxOutputTokens = 200 }
        val text = try {
            cleanNote(model.generateContent(request).candidates.firstOrNull()?.text.orEmpty())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val busy = e is GenAiException && e.errorCode in BUSY_CODES
            throw PanelException(if (busy) PanelError.MODEL_BUSY else PanelError.MODEL_FAILED, e)
        }
        return text.ifEmpty { throw PanelException(PanelError.MODEL_FAILED) }
    }

    private companion object {
        const val TAG = "LocalModel"
        val BUSY_CODES = setOf(
            GenAiException.ErrorCode.BUSY,
            GenAiException.ErrorCode.PER_APP_BATTERY_USE_QUOTA_EXCEEDED,
            GenAiException.ErrorCode.BACKGROUND_USE_BLOCKED,
        )
    }
}
