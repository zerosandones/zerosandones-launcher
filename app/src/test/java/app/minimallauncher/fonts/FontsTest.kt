package app.minimallauncher.fonts

import org.junit.Assert.assertEquals
import org.junit.Test

class FontsTest {

    @Test
    fun `makes a safe file name from whatever the file picker reports`() {
        assertEquals("Inter[opsz,wght].ttf", fontFileName("Inter[opsz,wght].ttf"))
        assertEquals("Lora Bold.otf", fontFileName("Lora Bold.OTF"))
        assertEquals("passwd.ttf", fontFileName("../../etc/passwd"))
        assertEquals("Lora.ttf", fontFileName("Lora.zip"))
        assertEquals("Font.ttf", fontFileName(null))
        assertEquals("Font.ttf", fontFileName(".."))
        assertEquals("Font.ttf", fontFileName("???.ttf"))
    }
}
