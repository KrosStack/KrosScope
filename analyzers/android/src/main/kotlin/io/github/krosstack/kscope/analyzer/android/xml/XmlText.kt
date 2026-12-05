package io.github.krosstack.kscope.analyzer.android.xml

/** A text inside an element, trimmed, and where it starts in the text. */
internal class XmlText(val value: String, private val start: Int, private val raw: String = value) {
    fun offsetOf(index: Int): Int = start + RawText.indexOf(raw, value, index)
}
