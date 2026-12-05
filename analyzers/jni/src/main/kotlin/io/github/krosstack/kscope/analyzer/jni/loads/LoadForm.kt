package io.github.krosstack.kscope.analyzer.jni.loads

import io.github.krosstack.kscope.analyzer.jni.lexing.SourceToken
import io.github.krosstack.kscope.analyzer.jni.lexing.TokenKind

internal const val LOAD_CALL_WINDOW = 6
internal const val LOAD_ARGUMENT_INDEX = 4
private const val AFTER_ARGUMENT_INDEX = 5

/**
 * One way to load a library: `System.loadLibrary("name")`, and what may follow its string argument. Kotlin also allows
 * a trailing comma before the closing parenthesis.
 */
internal class LoadForm(
    val owner: String,
    val method: String,
    val terminators: Set<String>,
    val isPath: Boolean = false,
) {
    val call = "$owner.$method"

    fun matches(window: List<SourceToken>, dialect: JvmDialect): Boolean {
        if (window.size < LOAD_CALL_WINDOW) return false
        val isCall = window[0].isIdentifier(owner) && window[1].isPunctuation(".") && window[2].isIdentifier(method)
        val isArgument = window[3].isPunctuation("(") && window[LOAD_ARGUMENT_INDEX].kind == TokenKind.STRING
        val isEnd = terminators.any(window[AFTER_ARGUMENT_INDEX]::isPunctuation) || hasTrailingComma(window, dialect)
        return isCall && isArgument && isEnd
    }

    private fun hasTrailingComma(window: List<SourceToken>, dialect: JvmDialect): Boolean =
        dialect == JvmDialect.KOTLIN && window.size > LOAD_CALL_WINDOW &&
            window[AFTER_ARGUMENT_INDEX].isPunctuation(",") && window[LOAD_CALL_WINDOW].isPunctuation(")")
}
