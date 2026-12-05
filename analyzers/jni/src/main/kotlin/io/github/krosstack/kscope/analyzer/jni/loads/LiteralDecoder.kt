package io.github.krosstack.kscope.analyzer.jni.loads

private const val UNICODE_DIGITS = 4
private const val HEX_RADIX = 16
private const val OCTAL_RADIX = 8
private val simpleEscapes = mapOf('t' to '\t', 'b' to '\b', 'n' to '\n', 'r' to '\r')
private val javaEscapes = mapOf('s' to " ", 'f' to "\u000c", '\n' to "")

/**
 * The value of the body of a string literal: its escapes decoded. Null when the literal is built, because a template
 * reference that no backslash escapes stands in it.
 */
internal object LiteralDecoder {
    fun decode(body: String, hasTemplates: Boolean): String? {
        val value = StringBuilder()
        var index = 0
        while (index < body.length) {
            val character = body[index]
            if (character == '$' && hasTemplates && startsTemplate(body, index + 1)) return null
            val isEscape = character == '\\' && index + 1 < body.length
            val escaped = if (isEscape) escapeAt(body, index + 1, hasTemplates) else null
            value.append(escaped?.first ?: character.toString())
            index += escaped?.second ?: 1
        }
        return value.toString()
    }

    private fun startsTemplate(body: String, index: Int): Boolean =
        body.getOrNull(index)?.let { it == '{' || it == '_' || it.isLetter() } == true

    private fun escapeAt(body: String, index: Int, hasTemplates: Boolean): Pair<String, Int>? {
        val code = body[index]
        val unicode = if (code == 'u') body.drop(index + 1).take(UNICODE_DIGITS).toIntOrNull(HEX_RADIX) else null
        val javaEscape = if (hasTemplates) null else javaEscapeAt(body, index)
        return when {
            unicode != null && index + UNICODE_DIGITS < body.length ->
                unicode.toChar().toString() to UNICODE_DIGITS + 2

            javaEscape != null -> javaEscape

            code in simpleEscapes -> simpleEscapes.getValue(code).toString() to 2

            code in "\\\"'$" -> code.toString() to 2

            else -> null
        }
    }

    private fun javaEscapeAt(body: String, index: Int): Pair<String, Int>? {
        val code = body[index]
        return if (code in '0'..'7') octalAt(body, index) else javaEscapes[code]?.let { it to 2 }
    }

    private fun octalAt(body: String, index: Int): Pair<String, Int> {
        val limit = if (body[index] in '0'..'3') 3 else 2
        val digits = body.drop(index).take(limit).takeWhile { it in '0'..'7' }
        return digits.toInt(OCTAL_RADIX).toChar().toString() to digits.length + 1
    }
}
