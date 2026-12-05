package io.github.krosstack.kscope.engine.structure

/** Translates a bracket expression of a Git ignore pattern into the character class of a Java regular expression. */
internal object GitCharacterClass {
    private const val NEGATIONS = "!^"
    private const val SPECIAL_IN_CLASS = "[]&^\\"
    private const val POSIX_START = "[:"
    private const val POSIX_END = ":]"

    private val posixClasses = mapOf(
        "alnum" to "\\p{Alnum}",
        "alpha" to "\\p{Alpha}",
        "blank" to "\\p{Blank}",
        "cntrl" to "\\p{Cntrl}",
        "digit" to "\\p{Digit}",
        "graph" to "\\p{Graph}",
        "lower" to "\\p{Lower}",
        "print" to "\\p{Print}",
        "punct" to "\\p{Punct}",
        "space" to "\\s",
        "upper" to "\\p{Upper}",
        "xdigit" to "\\p{XDigit}",
    )

    fun toJava(token: String): String {
        val body = token.substring(1, token.length - 1)
        val negated = body.firstOrNull()?.let { it in NEGATIONS } ?: false
        val members = members(if (negated) body.drop(1) else body)
        return when {
            members.isEmpty() -> Regex.escape(token)
            negated -> "(?!/)[^$members]"
            else -> "[$members]"
        }
    }

    private fun members(body: String): String {
        val result = StringBuilder()
        var index = 0
        while (index < body.length) {
            val posix = posixAt(body, index)
            if (posix != null) {
                result.append(posix.first)
                index += posix.second
            } else {
                index += appendMember(result, body, index)
            }
        }
        return result.toString()
    }

    private fun appendMember(result: StringBuilder, body: String, index: Int): Int {
        val escaped = body[index] == '\\' && index + 1 < body.length
        val literal = if (escaped) body[index + 1] else body[index]
        result.append(if (escaped || literal in SPECIAL_IN_CLASS) "\\$literal" else literal.toString())
        return if (escaped) 2 else 1
    }

    private fun posixAt(body: String, index: Int): Pair<String, Int>? {
        val end = body.indexOf(POSIX_END, index + POSIX_START.length)
        if (!body.startsWith(POSIX_START, index) || end < 0) return null
        val name = body.substring(index + POSIX_START.length, end)
        return posixClasses[name]?.let { it to end + POSIX_END.length - index }
    }
}
