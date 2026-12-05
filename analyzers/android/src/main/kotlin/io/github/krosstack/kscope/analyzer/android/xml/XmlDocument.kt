package io.github.krosstack.kscope.analyzer.android.xml

import io.github.krosstack.kscope.model.TextRange

/** The elements of a file, as far as they could be read: [error] says why reading stopped early, if it did. */
internal class XmlDocument(val root: XmlNode?, val error: String?, val text: String, private val lines: LineIndex) {
    fun range(start: Int, end: Int): TextRange = lines.range(start, end)

    fun wholeFile(): TextRange = lines.range(0, text.length)
}
