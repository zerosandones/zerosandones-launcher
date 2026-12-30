package app.minimallauncher.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.minimallauncher.apps.AppKey

private val SmallIcon = 36.dp
val ToolbarIcon = 52.dp

/** The icon beside an app's name. Draws nothing when those are turned off. */
@Composable
fun AppIcon(key: AppKey) {
    if (LocalIcons.current.beside) AppIcon(key, SmallIcon, Modifier.padding(end = 16.dp))
}

/** Space is kept while an icon loads so nothing jumps. */
@Composable
fun AppIcon(key: AppKey, size: Dp, modifier: Modifier = Modifier) {
    val (loader, pack) = LocalIcons.current
    if (loader == null) return
    // Always loaded at the largest size, as the loader keeps only one copy of each.
    val sizePx = with(LocalDensity.current) { ToolbarIcon.roundToPx() }
    var icon by remember(key, pack) { mutableStateOf(loader.cached(key, pack)) }
    LaunchedEffect(key, pack, loader.generation) { icon = loader.load(key, pack, sizePx) }
    Box(modifier.size(size)) {
        icon?.let { Image(it, contentDescription = null, Modifier.fillMaxSize()) }
    }
}
