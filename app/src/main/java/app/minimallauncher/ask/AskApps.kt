package app.minimallauncher.ask

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.content.edit

/** An app that a question can be sent to. */
data class AskApp(
    val component: ComponentName,
    val label: String,
    /** False if the app can only be opened, so the question has to be pasted. */
    val acceptsText: Boolean,
)

enum class AskResult { SENT, COPIED, FAILED }

/** Hands questions to AI apps through Android's share feature. The answer stays in that app. */
class AskApps(private val context: Context) {

    private val packageManager = context.packageManager
    private val prefs = context.getSharedPreferences("ask", Context.MODE_PRIVATE)

    /** AI apps first, then anything else that accepts text, so apps this list doesn't know still work. */
    fun list(): List<AskApp> {
        val sharing = packageManager.queryIntentActivities(shareIntent(""), 0)
            .map { it.activityInfo }
            .filter { it.exported && it.packageName != context.packageName }
            .map { AskApp(ComponentName(it.packageName, it.name), it.loadLabel(packageManager).toString(), true) }
        val openOnly = AI_PACKAGES.filter { ai -> sharing.none { it.component.packageName == ai } }.mapNotNull(::openOnly)
        return (sharing + openOnly).sortedWith(compareBy({ rank(it) }, { it.label.lowercase() }))
    }

    /** Null if none has been chosen, or it has been uninstalled. */
    fun default(): AskApp? {
        val saved = prefs.getString(DEFAULT, null)?.let(ComponentName::unflattenFromString) ?: return null
        return list().firstOrNull { it.component == saved }
    }

    /** An installed app that can make pictures, which not every AI app can. */
    fun pictureApp(): AskApp? = list().filter { it.component.packageName in PICTURE_PACKAGES }
        .minByOrNull { PICTURE_PACKAGES.indexOf(it.component.packageName) }

    fun setDefault(app: AskApp) = prefs.edit { putString(DEFAULT, app.component.flattenToString()) }

    fun ask(app: AskApp, question: String): AskResult {
        val intent = if (app.acceptsText) {
            shareIntent(question)
        } else {
            context.getSystemService(ClipboardManager::class.java)
                .setPrimaryClip(ClipData.newPlainText(app.label, question))
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        }
        return try {
            context.startActivity(intent.setComponent(app.component).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            if (app.acceptsText) AskResult.SENT else AskResult.COPIED
        } catch (_: ActivityNotFoundException) {
            AskResult.FAILED
        } catch (_: SecurityException) {
            AskResult.FAILED
        }
    }

    private fun openOnly(packageName: String): AskApp? = try {
        val label = packageManager.getApplicationInfo(packageName, 0).loadLabel(packageManager).toString()
        packageManager.getLaunchIntentForPackage(packageName)?.component?.let { AskApp(it, label, false) }
    } catch (_: PackageManager.NameNotFoundException) {
        null
    }

    private fun rank(app: AskApp) = AI_PACKAGES.indexOf(app.component.packageName).let { if (it < 0) AI_PACKAGES.size else 0 }

    private fun shareIntent(text: String) =
        Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)

    private companion object {
        const val DEFAULT = "default"
        val PICTURE_PACKAGES = listOf("com.google.android.apps.bard", "com.openai.chatgpt")
        val AI_PACKAGES = listOf(
            "com.anthropic.claude",
            "com.openai.chatgpt",
            "com.google.android.apps.bard", // Gemini
            "ai.perplexity.app.android",
            "com.microsoft.copilot",
            "ai.x.grok",
            "ai.mistral.chat",
            "com.deepseek.chat",
        )
    }
}
