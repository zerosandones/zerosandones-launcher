package app.minimallauncher.background

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BackgroundTest {

    @Test
    fun `tells light pictures from dark ones`() {
        assertTrue(isLight(intArrayOf(0xFFFFFFFF.toInt(), 0xFFF0E0C0.toInt())))
        assertFalse(isLight(intArrayOf(0xFF101030.toInt(), 0xFF000000.toInt(), 0xFFFFFFFF.toInt())))
        assertFalse(isLight(intArrayOf(0xFF0000FF.toInt())))
    }

    @Test
    fun `reads colour codes`() {
        assertEquals(0xFFA1B2C3.toInt(), parseColour(" #a1B2c3 "))
        assertEquals(0xFF000000.toInt(), parseColour("000000"))
        listOf("", "#fff", "12345g", "-12345", "11223344").forEach { assertNull(it, parseColour(it)) }
    }

    @Test
    fun `puts the description in the request`() {
        assertTrue(picturePrompt(" a misty forest. ").startsWith("Create an image: a misty forest. It is a phone wallpaper"))
    }
}
