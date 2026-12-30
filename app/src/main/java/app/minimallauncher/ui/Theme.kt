package app.minimallauncher.ui

import android.graphics.Typeface
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import app.minimallauncher.data.Appearance
import app.minimallauncher.fonts.FontOption
import app.minimallauncher.icons.IconLoader

/** The chosen font, for views that can't use the theme's text styles. */
val LocalTypeface = staticCompositionLocalOf<Typeface> { Typeface.DEFAULT }

/** Which icons to draw. [beside] is whether app names have them too; the toolbar always does. */
data class IconChoice(val loader: IconLoader? = null, val pack: String? = null, val beside: Boolean = false)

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
fun LauncherTheme(
    dark: Boolean,
    appearance: Appearance,
    fonts: List<FontOption>,
    icons: IconLoader,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    // Falls back to the phone's own font if the chosen one has gone.
    val font = fonts.firstOrNull { it.id == appearance.font && it.id.isNotEmpty() }
    val typography = remember(font) { if (font == null) Typography() else Typography().with(FontFamily(font.typeface)) }
    val colours = when {
        appearance.wallpaperColours && dark -> dynamicDarkColorScheme(context)
        appearance.wallpaperColours -> dynamicLightColorScheme(context)
        dark -> PlainDark
        else -> PlainLight
    }
    CompositionLocalProvider(
        LocalTypeface provides (font?.typeface ?: Typeface.DEFAULT),
        LocalDensity provides EvenlyScaled(density, appearance.textSize / 100f),
        LocalIcons provides IconChoice(icons, appearance.iconPack, appearance.showIcons),
    ) {
        MaterialTheme(colorScheme = colours, typography = typography, content = content)
    }
}

/**
 * Applies the launcher's own text size on top of the phone's. Android enlarges big text less than
 * small text, which would leave the clock almost the same size, so [scale] is applied to all equally.
 */
private data class EvenlyScaled(private val phone: Density, private val scale: Float) : Density {
    override val density: Float get() = phone.density
    override val fontScale: Float get() = phone.fontScale * scale
    override fun TextUnit.toDp(): Dp = with(phone) { toDp() } * scale
    override fun Dp.toSp(): TextUnit = with(phone) { (this@toSp / scale).toSp() }
}

private fun Typography.with(font: FontFamily) = Typography(
    displayLarge = displayLarge.copy(fontFamily = font),
    displayMedium = displayMedium.copy(fontFamily = font),
    displaySmall = displaySmall.copy(fontFamily = font),
    headlineLarge = headlineLarge.copy(fontFamily = font),
    headlineMedium = headlineMedium.copy(fontFamily = font),
    headlineSmall = headlineSmall.copy(fontFamily = font),
    titleLarge = titleLarge.copy(fontFamily = font),
    titleMedium = titleMedium.copy(fontFamily = font),
    titleSmall = titleSmall.copy(fontFamily = font),
    bodyLarge = bodyLarge.copy(fontFamily = font),
    bodyMedium = bodyMedium.copy(fontFamily = font),
    bodySmall = bodySmall.copy(fontFamily = font),
    labelLarge = labelLarge.copy(fontFamily = font),
    labelMedium = labelMedium.copy(fontFamily = font),
    labelSmall = labelSmall.copy(fontFamily = font),
)
