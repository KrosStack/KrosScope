package io.github.krosstack.kscope.analyzer.schema.web.output

import io.github.krosstack.kscope.analyzer.schema.lexing.SourceToken
import io.github.krosstack.kscope.analyzer.schema.lexing.TokenKind
import io.github.krosstack.kscope.analyzer.schema.lexing.afterBalanced
import io.github.krosstack.kscope.analyzer.schema.web.output.ConfigObjectLookup.Found
import io.github.krosstack.kscope.analyzer.schema.web.output.ConfigObjectLookup.Missing
import io.github.krosstack.kscope.analyzer.schema.web.output.ConfigObjectLookup.Unidentified

private const val FUNCTION_HEAD = 2
private const val ARROW_LENGTH = 2

/**
 * Finds the config object held by `export default` or `module.exports =`, passed to `defineConfig` among the
 * arguments of the call that the export expression is, or returned by a function or an arrow there. An arrow with
 * an expression body yields its object; a function with a block body yields the object of its only `return`. A
 * function with several returns, or one that returns anything but an object literal, has no config object that can
 * be told.
 */
internal class ConfigObjectLocator(private val tokens: List<SourceToken>) {
    fun lookup(): ConfigObjectLookup {
        val exportStart = tokens.indices.firstNotNullOfOrNull(::expressionAfterExport)
        val exported = exportStart?.let(::expressionAt)
        if (exported is Found) return exported
        val calls = tokens.indices.filter { index ->
            tokens[index].isIdentifier("defineConfig") && tokens.hasPunctuationAt(index + 1, "(")
        }
        val arguments = exportStart?.let(::callArguments)
        val call = calls.firstOrNull { arguments != null && it in arguments }
        return when {
            call != null -> expressionAt(call + 2)
            exportStart != null || calls.isNotEmpty() -> Unidentified
            else -> Missing
        }
    }

    private fun expressionAfterExport(index: Int): Int? {
        val token = tokens[index]
        return when {
            token.isIdentifier("default") && tokens.hasIdentifierAt(index - 1, "export") -> index + 1
            token.isIdentifier("exports") && isExportsAssignmentAt(index) -> index + 2
            else -> null
        }
    }

    private fun callArguments(start: Int): IntRange? {
        var callee = start
        while (tokens.hasPunctuationAt(callee, "(")) callee++
        while (tokens.getOrNull(callee)?.kind == TokenKind.IDENTIFIER && tokens.hasPunctuationAt(callee + 1, ".")) {
            callee += 2
        }
        val isCall = tokens.getOrNull(callee)?.kind == TokenKind.IDENTIFIER && tokens.hasPunctuationAt(callee + 1, "(")
        return if (isCall) (callee + 2) until tokens.afterBalanced(callee + 1, "(", ")") else null
    }

    private fun expressionAt(index: Int): ConfigObjectLookup {
        val token = tokens.getOrNull(index) ?: return Unidentified
        return when {
            token.isPunctuation("{") -> Found(index)
            token.isPunctuation("[") -> if (tokens.hasPunctuationAt(index + 1, "{")) Found(index + 1) else Unidentified
            token.isIdentifier("defineConfig") && tokens.hasPunctuationAt(index + 1, "(") -> expressionAt(index + 2)
            token.isPunctuation("(") -> parenthesizedAt(index)
            else -> functionAt(index)
        }
    }

    private fun parenthesizedAt(open: Int): ConfigObjectLookup {
        val after = tokens.afterBalanced(open, "(", ")")
        return if (isArrowAt(after)) bodyAt(after + ARROW_LENGTH) else expressionAt(open + 1)
    }

    private fun functionAt(index: Int): ConfigObjectLookup {
        val token = tokens[index]
        return when {
            token.isIdentifier("async") -> expressionAt(index + 1)
            token.isIdentifier("function") -> functionBodyAt(index + 1)
            token.kind == TokenKind.IDENTIFIER && isArrowAt(index + 1) -> bodyAt(index + 1 + ARROW_LENGTH)
            else -> Unidentified
        }
    }

    private fun functionBodyAt(index: Int): ConfigObjectLookup {
        val parameters = (index..index + FUNCTION_HEAD).firstOrNull { tokens.hasPunctuationAt(it, "(") }
        val open = parameters ?: return Unidentified
        val body = tokens.afterBalanced(open, "(", ")")
        return if (tokens.hasPunctuationAt(body, "{")) returnedObjectIn(body) else Unidentified
    }

    private fun bodyAt(index: Int): ConfigObjectLookup =
        if (tokens.hasPunctuationAt(index, "{")) returnedObjectIn(index) else expressionAt(index)

    private fun returnedObjectIn(open: Int): ConfigObjectLookup {
        val after = tokens.afterBalanced(open, "{", "}")
        val returns = FactoryReturns(tokens).inside((open + 1) until maxOf(after - 1, open + 1))
        val returned = returns.singleOrNull()
        val isObject = returned != null && tokens.hasPunctuationAt(returned + 1, "{")
        return if (isObject) Found(returned + 1) else Unidentified
    }

    private fun isArrowAt(index: Int): Boolean =
        tokens.hasPunctuationAt(index, "=") && tokens.hasPunctuationAt(index + 1, ">")

    private fun isExportsAssignmentAt(index: Int): Boolean {
        val isMember = tokens.hasPunctuationAt(index - 1, ".")
        val isAssigned = tokens.hasPunctuationAt(index + 1, "=") && !tokens.hasPunctuationAt(index + 2, "=")
        return isMember && isAssigned
    }
}
