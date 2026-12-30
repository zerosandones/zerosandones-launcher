package app.minimallauncher.icons

import app.minimallauncher.testXmlParser
import org.junit.Assert.assertEquals
import org.junit.Test

class AppFilterTest {

    private fun parse(xml: String) = parseAppFilter(testXmlParser(xml))

    @Test
    fun `reads components, including short class names`() {
        val icons = parse(
            """<resources>
                <item component="ComponentInfo{com.a/com.a.Main}" drawable="a" />
                <item component="ComponentInfo{com.b/.Main}" drawable="b" />
            </resources>""",
        )
        assertEquals(mapOf("com.a/com.a.Main" to "a", "com.b/com.b.Main" to "b"), icons)
    }

    @Test
    fun `skips entries it cannot use`() {
        val icons = parse(
            """<resources>
                <iconback img1="back" /><scale factor="0.8" />
                <item component=":BROWSER" drawable="browser" />
                <item component="ComponentInfo{com.a}" drawable="a" />
                <item component="ComponentInfo{com.b/com.b.Main" drawable="b" />
                <item component="ComponentInfo{com.c/com.c.Main}" />
                <item component="ComponentInfo{com.d/com.d.Main}" drawable=" " />
                <item drawable="e" />
                <calendar component="ComponentInfo{com.f/com.f.Main}" prefix="day_" />
            </resources>""",
        )
        assertEquals(emptyMap<String, String>(), icons)
    }

    @Test
    fun `first entry wins`() {
        val item = """<item component="ComponentInfo{com.a/com.a.Main}" drawable="%s" />"""
        assertEquals(mapOf("com.a/com.a.Main" to "one"), parse("<r>${item.format("one")}${item.format("two")}</r>"))
    }
}
