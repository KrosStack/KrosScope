package io.github.krosstack.kscope.service.map.explorer.selection

internal class SignatureTokens(private val signature: String) {
    fun code(): String {
        val code = signature.toCharArray()
        var position = 0
        while (position < signature.length) {
            val end = tokenEnd(position)
            if (end > position) code.fill(' ', position, end)
            position = maxOf(position + 1, end)
        }
        return code.concatToString()
    }

    fun afterIdentifier(name: String): Int {
        var position = 0
        while (position < signature.length) {
            val end = tokenEnd(position)
            if (matchesIdentifier(name, position, end)) return maxOf(end, position + name.length)
            position = maxOf(position + 1, end)
        }
        return -1
    }

    private fun matchesIdentifier(name: String, position: Int, end: Int): Boolean = when {
        signature[position] == '`' -> end > position + 1 && signature[end - 1] == '`' &&
            signature.substring(position + 1, end - 1) == name

        end > position -> false

        else -> signature.startsWith(name, position) && !isIdentifierPart(position - 1) &&
            !isIdentifierPart(position + name.length)
    }

    private fun isIdentifierPart(position: Int): Boolean =
        signature.getOrNull(position)?.let { Character.isJavaIdentifierPart(it) } == true

    private fun tokenEnd(position: Int): Int = when {
        signature[position] == '@' -> annotationEnd(position)
        signature[position] == '`' -> backtickedEnd(position)
        signature.startsWith("\"\"\"", position) -> rawStringEnd(position)
        signature.startsWith("//", position) -> signature.indexOf('\n', position).takeIf { it >= 0 } ?: signature.length
        signature.startsWith("/*", position) -> commentEnd(position)
        signature[position] == '"' || signature[position] == '\'' -> quotedEnd(position)
        else -> position
    }

    private fun annotationEnd(start: Int): Int {
        var position = start + 1
        while (position < signature.length && (isIdentifierPart(position) || signature[position] in ".:")) {
            position++
        }
        val open = (position until signature.length).firstOrNull { !signature[it].isWhitespace() }
        return if (open != null && signature[open] == '(') annotationArgumentsEnd(open) else position
    }

    private fun annotationArgumentsEnd(open: Int): Int {
        var position = open + 1
        var depth = 1
        while (position < signature.length && depth > 0) {
            val end = tokenEnd(position)
            if (end > position) {
                position = end
            } else {
                when (signature[position]) {
                    '(' -> depth++
                    ')' -> depth--
                }
                position++
            }
        }
        return position
    }

    private fun backtickedEnd(position: Int): Int {
        val end = signature.indexOf('`', position + 1)
        return if (end < 0) signature.length else end + 1
    }

    private fun rawStringEnd(position: Int): Int {
        val end = signature.indexOf("\"\"\"", position + RAW_QUOTE_LENGTH)
        return if (end < 0) signature.length else end + RAW_QUOTE_LENGTH
    }

    private fun quotedEnd(start: Int): Int {
        var position = start + 1
        while (position < signature.length) {
            val character = signature[position++]
            when (character) {
                '\\' -> position = minOf(position + 1, signature.length)
                signature[start] -> return position
            }
        }
        return position
    }

    private fun commentEnd(start: Int): Int {
        var position = start + 2
        var depth = 1
        while (position < signature.length && depth > 0) {
            when {
                signature.startsWith("/*", position) -> {
                    depth++
                    position += 2
                }

                signature.startsWith("*/", position) -> {
                    depth--
                    position += 2
                }

                else -> position++
            }
        }
        return position
    }

    private companion object {
        const val RAW_QUOTE_LENGTH = 3
    }
}
