package app.minimallauncher.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import app.minimallauncher.data.Appearance
import app.minimallauncher.icons.IconLoader

/** The launcher's own text size choice, for views that can't use [LocalDensity]. */
val LocalTextScale = staticCompositionLocalOf { 1f }

/** Which icons to draw. The loader is null when icons are turned off. */
data class IconChoice(val loader: IconLoader? = null, val pack: String? = null)

val LocalIcons = staticCompositionLocalOf { IconChoice() }

private val PlainLight = lightColorScheme(
    primary = Color(0xFF3A3A3A),
    background = Color.White,
    surface = Color.White,
)
private val PlainDark = darkColorScheme(
    primary = Color(0xFFE0E0E0),
    background = Color.Black,
    surface = Color.Black,
)

@Composable
fun LauncherTheme(dark: Boolean, appearance: Appearance, icons: IconLoader, content: @Composable () -> Unit) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val scale = appearance.textSize.scale
    val colours = when {
        appearance.wallpaperColours && dark -> dynamicDarkColorScheme(context)
        appearance.wallpaperColours -> dynamicLightColorScheme(context)
        dark -> PlainDark
        else -> PlainLight
    }
    CompositionLocalProvider(
        LocalTextScale provides scale,
        LocalDensity provides Density(density.density, density.fontScale * scale),
        LocalIcons provides if (appearance.showIcons) IconChoice(icons, appearance.iconPack) else IconChoice(),
    ) {
        MaterialTheme(colorScheme = colours, content = content)
    }
}
