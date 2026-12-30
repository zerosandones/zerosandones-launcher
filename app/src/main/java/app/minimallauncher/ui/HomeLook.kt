package app.minimallauncher.ui

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import app.minimallauncher.background.Picture
import app.minimallauncher.data.Appearance

/** Colours for the home screen, where text sits on a picture and not on the theme's own background. */
data class HomeLook(val text: Color = Color.White, val tint: Color = Color.Black.copy(alpha = 0.4f)) {
    val faint: Color get() = text.copy(alpha = 0.75f)
    val darkText: Boolean get() = text.luminance() < 0.18f
}

val LocalHomeLook = staticCompositionLocalOf { HomeLook() }

/** Without a chosen colour, text is dark on light pictures and white otherwise. The tint is always the opposite. */
fun homeLook(appearance: Appearance, picture: Picture?): HomeLook {
    val text = appearance.homeTextColour?.let { Color(it) } ?: if (picture?.isLight == true) Color.Black else Color.White
    val tint = if (HomeLook(text).darkText) Color.White else Color.Black
    return HomeLook(text, tint.copy(alpha = appearance.homeTint / 100f))
}
