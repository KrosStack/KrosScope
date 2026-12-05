package io.github.krosstack.kscope.analyzer.schema.web.map

private const val BYTE_ORDER_MARK = "\uFEFF"
private const val SECURITY_PREFIX = ")]}'"

/** The JSON of a source map as the file holds it: after a byte order mark and the prefix that guards scripts. */
internal object SourceMapText {
    fun bodyOf(text: String): String =
        text.removePrefix(BYTE_ORDER_MARK).trimStart().removePrefix(SECURITY_PREFIX).trimStart()
}
