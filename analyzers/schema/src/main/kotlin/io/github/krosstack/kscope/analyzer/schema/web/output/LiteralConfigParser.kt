package io.github.krosstack.kscope.analyzer.schema.web.output

import io.github.krosstack.kscope.analyzer.schema.lexing.SourceToken
import io.github.krosstack.kscope.analyzer.schema.lexing.TokenKind

private const val MAX_LITERAL_DEPTH = 64
private const val MAX_NUMBER_LENGTH = 64
private val literalIdentifiers = setOf("true", "false", "null")
private val numericLiteral = Regex(
    """(?:(?:0|[1-9](?:_?[0-9])*)(?:\.(?:[0-9](?:_?[0-9])*)?)?|\.[0-9](?:_?[0-9])*)""" +
        """(?:[eE][+-]?[0-9](?:_?[0-9])*)?|(?:0|[1-9](?:_?[0-9])*)n|""" +
        """0[xX][0-9a-fA-F](?:_?[0-9a-fA-F])*n?|0[oO][0-7](?:_?[0-7])*n?|0[bB][01](?:_?[01])*n?""",
)

/** Accepts only literal objects and arrays, without executable expressions or inherited properties. */
internal class LiteralConfigParser(private val tokens: List<SourceToken>) {
    private var position = 0

    fun objectAt(start: Int): Int? {
        position = start
        return if (objectLiteral(depth = 0)) position else null
    }

    private fun objectLiteral(depth: Int): Boolean {
        if (depth >= MAX_LITERAL_DEPTH || !take("{")) return false
        var valid = true
        while (valid && !tokens.hasPunctuationAt(position, "}")) {
            valid = key() && take(":") && value(depth + 1)
            if (!take(",")) break
        }
        return valid && take("}")
    }

    private fun arrayLiteral(depth: Int): Boolean {
        if (depth >= MAX_LITERAL_DEPTH || !take("[")) return false
        var valid = true
        while (valid && !tokens.hasPunctuationAt(position, "]")) {
            valid = value(depth + 1)
            if (!take(",")) break
        }
        return valid && take("]")
    }

    private fun key(): Boolean {
        val token = tokens.getOrNull(position) ?: return false
        val name = when (token.kind) {
            TokenKind.STRING -> ConfigLiterals.stringOf(token)
            TokenKind.IDENTIFIER -> token.text.takeUnless { it.startsWith('`') }
            TokenKind.NUMBER -> token.text.takeIf { scalar(token) }
            TokenKind.PUNCTUATION -> null
        }
        val accepted = name != null && name != "__proto__"
        if (accepted) position++
        return accepted
    }

    private fun value(depth: Int): Boolean {
        val token = tokens.getOrNull(position) ?: return false
        return when {
            token.isPunctuation("{") -> objectLiteral(depth)

            token.isPunctuation("[") -> arrayLiteral(depth)

            scalar(token) || (token.kind == TokenKind.IDENTIFIER && token.text in literalIdentifiers) -> {
                position++
                true
            }

            else -> false
        }
    }

    private fun scalar(token: SourceToken): Boolean = when (token.kind) {
        TokenKind.STRING -> ConfigLiterals.stringOf(token) != null
        TokenKind.IDENTIFIER -> token.text.startsWith('`') && ConfigLiterals.stringOf(token) != null
        TokenKind.NUMBER -> token.text.length <= MAX_NUMBER_LENGTH && numericLiteral.matches(token.text)
        TokenKind.PUNCTUATION -> false
    }

    private fun take(punctuation: String): Boolean {
        if (!tokens.hasPunctuationAt(position, punctuation)) return false
        position++
        return true
    }
}
