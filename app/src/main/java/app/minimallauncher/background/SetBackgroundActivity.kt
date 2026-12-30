package app.minimallauncher.background

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.IntentCompat
import androidx.lifecycle.lifecycleScope
import app.minimallauncher.MainActivity
import app.minimallauncher.R
import kotlinx.coroutines.launch

/** Receives a picture shared from another app. Asks first, since any app can send one. */
class SetBackgroundActivity : ComponentActivity() {

    private var picture by mutableStateOf<Picture?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val background = Background.get(this)
        val uri = IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)
        lifecycleScope.launch {
            picture = uri?.let { background.read(it) }
            if (picture == null) fail()
        }
        setContent {
            val colours = if (isSystemInDarkTheme()) dynamicDarkColorScheme(this) else dynamicLightColorScheme(this)
            MaterialTheme(colours) {
                picture?.let { shown ->
                    AlertDialog(
                        onDismissRequest = ::finish,
                        title = { Text(stringResource(R.string.background_confirm)) },
                        text = { Image(shown.bitmap.asImageBitmap(), null, Modifier.heightIn(max = 400.dp)) },
                        confirmButton = {
                            TextButton({
                                lifecycleScope.launch { if (background.set(shown)) goHome() else fail() }
                            }) { Text(stringResource(R.string.background_use)) }
                        },
                        dismissButton = { TextButton(::finish) { Text(stringResource(R.string.cancel)) } },
                    )
                }
            }
        }
    }

    private fun goHome() {
        startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        finish()
    }

    private fun fail() {
        Toast.makeText(this, R.string.background_failed, Toast.LENGTH_LONG).show()
        finish()
    }
}
