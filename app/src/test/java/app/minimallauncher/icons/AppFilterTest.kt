package app.minimallauncher.icons

import org.junit.Assert.assertEquals
import org.junit.Test
import org.xmlpull.v1.XmlPullParser
import java.io.StringReader
import java.lang.reflect.Proxy
import javax.xml.stream.XMLInputFactory
import javax.xml.stream.XMLStreamConstants

class AppFilterTest {

    /** Android's XML parser is not available in local tests, so this adapts the JDK's. */
    private fun parse(xml: String): Map<String, String> {
        val reader = XMLInputFactory.newInstance().createXMLStreamReader(StringReader(xml))
        val parser = Proxy.newProxyInstance(
            javaClass.classLoader,
            arrayOf(XmlPullParser::class.java),
        ) { _, method, args ->
            when (method.name) {
                "next" -> when (reader.next()) {
                    XMLStreamConstants.START_ELEMENT -> XmlPullParser.START_TAG
                    XMLStreamConstants.END_ELEMENT -> XmlPullParser.END_TAG
                    XMLStreamConstants.END_DOCUMENT -> XmlPullParser.END_DOCUMENT
                    else -> XmlPullParser.TEXT
                }
                "getName" -> reader.localName
                "getAttributeValue" -> reader.getAttributeValue(null, args[1] as String)
                else -> error("Unexpected call: ${method.name}")
            }
        } as XmlPullParser
        return parseAppFilter(parser)
    }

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
