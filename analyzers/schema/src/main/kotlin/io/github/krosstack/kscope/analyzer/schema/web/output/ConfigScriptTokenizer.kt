package io.github.krosstack.kscope.analyzer.schema.web.output

import io.github.krosstack.kscope.analyzer.schema.Span
import io.github.krosstack.kscope.analyzer.schema.lexing.SourceCursor
import io.github.krosstack.kscope.analyzer.schema.lexing.SourceToken
import io.github.krosstack.kscope.analyzer.schema.lexing.TokenKind

private const val ESCAPED_CRLF_LENGTH = 3

internal data class ConfigScriptTokens(val tokens: List<SourceToken>, val complete: Boolean)

/**
 * Supplies JavaScript tokens only for the strict reading of complete constant scripts. Numeric literals stay
 * in one token for strict validation; interpolation, a carriage return inside a template (JavaScript rewrites it),
 * slash expressions and unclosed quotes or comments stop reading.
 */
internal class ConfigScriptTokenizer(text: String) {
    private val source = SourceCursor(text)
    private val hashbangOffset = if (text.startsWith('\uFEFF')) 1 else 0

    fun read(): ConfigScriptTokens {
        val tokens = mutableListOf<SourceToken>()
        var complete = true
        while (!source.isAtEnd && complete) {
            complete = skipTrivia()
            if (source.isAtEnd || !complete) break
            val start = source.offset
            val kind = kindAtCursor()
            complete = readToken(kind)
            val text = source.text.substring(start, source.offset)
            if (complete) tokens += SourceToken(kind, text, Span(start, source.offset))
        }
        return ConfigScriptTokens(tokens, complete)
    }

    private fun skipTrivia(): Boolean {
        var complete = true
        while (!source.isAtEnd && complete) {
            when {
                source.current.isWhitespace() || source.current == '\uFEFF' -> source.advance()
                source.offset == hashbangOffset && source.startsWith("#!") -> skipLine()
                source.startsWith("//") -> skipLine()
                source.startsWith("/*") -> complete = skipComment()
                else -> return true
            }
        }
        return complete
    }

    private fun skipLine() {
        while (!source.isAtEnd && source.current !in "\r\n\u2028\u2029") source.advance()
    }

    private fun skipComment(): Boolean {
        source.advanceTo(source.offset + 2)
        while (!source.isAtEnd && !source.startsWith("*/")) source.advance()
        if (source.isAtEnd) return false
        source.advanceTo(source.offset + 2)
        return true
    }

    private fun kindAtCursor(): TokenKind = when {
        source.current in "\"'" -> TokenKind.STRING
        source.current == '`' || (isIdentifierPart(source.current) && !source.current.isDigit()) -> TokenKind.IDENTIFIER
        source.current.isDigit() -> TokenKind.NUMBER
        source.current == '.' && source.text.getOrNull(source.offset + 1)?.isDigit() == true -> TokenKind.NUMBER
        else -> TokenKind.PUNCTUATION
    }

    private fun readToken(kind: TokenKind): Boolean = when {
        source.current == '/' -> false

        source.current in "\"'`" -> quoted()

        kind == TokenKind.IDENTIFIER -> advanceWhile(::isIdentifierPart)

        kind == TokenKind.NUMBER -> advanceWhile {
            isIdentifierPart(it) || it == '.' || (it in "+-" && source.text[source.offset - 1] in "eE")
        }

        else -> {
            source.advance()
            true
        }
    }

    private fun quoted(): Boolean {
        val quote = source.current
        source.advance()
        while (!source.isAtEnd && source.current != quote) {
            if (!supportedContent(quote)) return false
            source.advanceTo(source.offset + quotedCharacterLength())
        }
        val closed = !source.isAtEnd
        if (closed) source.advance()
        return closed
    }

    private fun supportedContent(quote: Char): Boolean =
        if (quote == '`') !source.startsWith("\${") && source.current != '\r' else source.current !in "\r\n"

    private fun quotedCharacterLength(): Int = when {
        source.startsWith("\\\r\n") -> ESCAPED_CRLF_LENGTH
        source.current == '\\' -> 2
        else -> 1
    }

    private fun advanceWhile(accepts: (Char) -> Boolean): Boolean {
        while (!source.isAtEnd && accepts(source.current)) source.advance()
        return true
    }

    private fun isIdentifierPart(character: Char): Boolean =
        character.isLetterOrDigit() || character == '_' || character == '$'
}
