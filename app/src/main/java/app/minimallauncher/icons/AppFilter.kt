package app.minimallauncher.icons

import org.xmlpull.v1.XmlPullParser

private val componentPattern = Regex("""ComponentInfo\{\s*([^/{}\s]+)/([^/{}\s]+)\s*\}""")

/**
 * Reads an icon pack's appfilter.xml into a map from "package/class" to drawable name. Entries that
 * are malformed or not for a specific activity are skipped, since real packs contain plenty of both.
 */
fun parseAppFilter(parser: XmlPullParser): Map<String, String> {
    val icons = HashMap<String, String>()
    while (true) {
        when (parser.next()) {
            XmlPullParser.END_DOCUMENT -> return icons
            XmlPullParser.START_TAG -> {
                if (parser.name != "item") continue
                val component = parser.getAttributeValue(null, "component") ?: continue
                val drawable = parser.getAttributeValue(null, "drawable")?.trim()
                if (drawable.isNullOrEmpty()) continue
                val (packageName, className) = componentPattern.matchEntire(component.trim())?.destructured ?: continue
                val fullClass = if (className.startsWith(".")) packageName + className else className
                icons.putIfAbsent("$packageName/$fullClass", drawable)
            }
        }
    }
}
