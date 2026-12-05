package io.github.krosstack.kscope.analyzer.android.xml

import javax.xml.stream.XMLStreamConstants
import javax.xml.stream.XMLStreamReader

private val attributeSyntax = Regex("""([^\s=/<>"']+)\s*=\s*(?:"([^"]*)"|'([^']*)')""")

internal class TreeBuilder(
    private val text: String,
    private val lines: LineIndex,
    private val reader: XMLStreamReader,
    private val start: Int,
) {
    var root: XmlNode? = null
        private set
    private val open = ArrayDeque<XmlNode>()
    private var previousEnd = 0

    fun run() {
        while (reader.hasNext()) {
            when (reader.next()) {
                XMLStreamConstants.START_ELEMENT -> start()
                XMLStreamConstants.END_ELEMENT -> end()
                XMLStreamConstants.CHARACTERS -> characters()
                else -> Unit
            }
            previousEnd = currentOffset()
        }
    }

    private fun currentOffset(): Int {
        val line = reader.location.lineNumber
        val column = reader.location.columnNumber + if (line == 1) start else 0
        return lines.offsetOf(line, column).coerceIn(0, text.length)
    }

    private fun start() {
        val tagEnd = currentOffset()
        val tagStart = text.lastIndexOf('<', tagEnd - 1).coerceAtLeast(0)
        val node = XmlNode(
            namespace = reader.namespaceURI?.takeIf { it.isNotEmpty() },
            name = reader.localName,
            attributes = attributesOf(tagStart, tagEnd),
            startOffset = tagStart,
        )
        node.endOffset = tagEnd
        val parent = open.lastOrNull()
        when {
            parent != null -> parent.children += node
            root == null -> root = node
        }
        open.addLast(node)
    }

    private fun end() {
        open.removeLastOrNull()?.endOffset = currentOffset()
    }

    private fun characters() {
        val value = reader.text.trim()
        val parent = open.lastOrNull()
        if (value.isEmpty() || parent == null) return
        val raw = text.substring(previousEnd, currentOffset().coerceAtLeast(previousEnd))
        val inRaw = raw.indexOf(value).takeIf { it >= 0 }
            ?: RawText.indexOf(raw, reader.text, reader.text.indexOf(value))
        parent.texts += XmlText(value, previousEnd + inRaw, raw.substring(inRaw))
    }

    private fun attributesOf(tagStart: Int, tagEnd: Int): List<XmlAttribute> {
        val tagText = text.substring(tagStart, tagEnd)
        val spellings = attributeSyntax.findAll(tagText).associate { match ->
            match.groupValues[1] to checkNotNull(match.groups[2] ?: match.groups[3])
        }
        return List(reader.attributeCount) { index ->
            val prefix = reader.getAttributePrefix(index)
            val local = reader.getAttributeLocalName(index)
            val spelling = spellings[if (prefix.isNullOrEmpty()) local else "$prefix:$local"]
            val value = reader.getAttributeValue(index)
            XmlAttribute(
                namespace = reader.getAttributeNamespace(index)?.takeIf { it.isNotEmpty() },
                name = local,
                value = value,
                valueStart = spelling?.let { tagStart + it.range.first } ?: tagStart,
                raw = spelling?.value ?: value,
            )
        }
    }
}
