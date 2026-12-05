package io.github.krosstack.kscope.analyzer.android.xml

import java.io.StringReader
import javax.xml.stream.XMLInputFactory
import javax.xml.stream.XMLStreamException

private const val BYTE_ORDER_MARK = '\uFEFF'

/**
 * Reads XML with the JDK's StAX parser, which reports the line and column at the end of each event. The start of a
 * tag and the position of each attribute value are found from the tag text itself, so that a reference on its own
 * line of a multi-line tag is located on that line.
 */
internal class XmlReader {
    private val factory = XMLInputFactory.newFactory().apply {
        setProperty(XMLInputFactory.SUPPORT_DTD, false)
        setProperty(XMLInputFactory.IS_SUPPORTING_EXTERNAL_ENTITIES, false)
        setProperty(XMLInputFactory.IS_COALESCING, true)
    }

    fun parse(text: String): XmlDocument {
        val lines = LineIndex(text)
        val start = if (text.startsWith(BYTE_ORDER_MARK)) 1 else 0
        val reader = try {
            factory.createXMLStreamReader(StringReader(text.substring(start)))
        } catch (failure: XMLStreamException) {
            return XmlDocument(null, describe(failure), text, lines)
        }
        val builder = TreeBuilder(text, lines, reader, start)
        val error = try {
            builder.run()
            null
        } catch (failure: XMLStreamException) {
            describe(failure)
        } finally {
            reader.close()
        }
        return XmlDocument(builder.root, error, text, lines)
    }

    private fun describe(failure: XMLStreamException) =
        "line ${failure.location?.lineNumber}: ${failure.message?.substringAfter("Message: ")?.trim()}"
}
