package app.minimallauncher.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import app.minimallauncher.apps.AppKey

private val IconSize = 36.dp

/** Draws nothing when icons are turned off. Space is kept while an icon loads so text doesn't jump. */
@Composable
fun AppIcon(key: AppKey) {
    val (loader, pack) = LocalIcons.current
    if (loader == null) return
    val sizePx = with(LocalDensity.current) { IconSize.roundToPx() }
    var icon by remember(key, pack) { mutableStateOf(loader.cached(key, pack)) }
    LaunchedEffect(key, pack, loader.generation) { icon = loader.load(key, pack, sizePx) }
    Box(Modifier.padding(end = 16.dp).size(IconSize)) {
        icon?.let { Image(it, contentDescription = null) }
    }
}
