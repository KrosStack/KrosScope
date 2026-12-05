package io.github.krosstack.kscope.analyzer.android.xml

/**
 * The decoded value of an attribute, without the quotes, and where its [raw] spelling starts in the text. Entities make
 * the two differ in length, so a position in the value is turned into one in the text by [offsetOf].
 */
internal class XmlAttribute(
    val namespace: String?,
    val name: String,
    val value: String,
    val valueStart: Int,
    private val raw: String = value,
) {
    /** The offset in the text of the character at [index] of the decoded value; [index] may be its length. */
    fun offsetOf(index: Int): Int = valueStart + RawText.indexOf(raw, value, index)
}
