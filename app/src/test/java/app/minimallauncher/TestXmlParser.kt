package app.minimallauncher

import org.xmlpull.v1.XmlPullParser
import java.io.StringReader
import java.lang.reflect.Proxy
import javax.xml.stream.XMLInputFactory
import javax.xml.stream.XMLStreamConstants

/** Android's XML parser is not available in local tests, so this adapts the JDK's. */
fun testXmlParser(xml: String): XmlPullParser {
    val reader = XMLInputFactory.newInstance().createXMLStreamReader(StringReader(xml))
    return Proxy.newProxyInstance(
        XmlPullParser::class.java.classLoader,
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
            "getText" -> reader.text
            "getAttributeValue" -> reader.getAttributeValue(null, args[1] as String)
            else -> error("Unexpected call: ${method.name}")
        }
    } as XmlPullParser
}
