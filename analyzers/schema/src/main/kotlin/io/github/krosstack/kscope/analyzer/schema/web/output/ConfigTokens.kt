package io.github.krosstack.kscope.analyzer.schema.web.output

import io.github.krosstack.kscope.analyzer.schema.lexing.SourceToken
import io.github.krosstack.kscope.analyzer.schema.lexing.TokenKind
import io.github.krosstack.kscope.analyzer.schema.lexing.afterBalanced

private val openings = setOf("{", "[", "(")
private val closings = setOf("}", "]", ")")

/**
 * The properties of a bundler config, found lexically. A complete constant script uses the JavaScript tokens and
 * lookup of [ConstantConfigParser]; an exported identifier is read only by this strict reading. Otherwise the original
 * tokens and lookup apply: a config object declared before the export and not exported as an object literal is
 * computed.
 * A property is a key followed by a colon; a key written alone is a shorthand for a variable, so its value is
 * computed, and so is the value that a spread in an object may set. The last assignment of a key in an object decides.
 * The top-level properties are those of the config object: the object that `defineConfig` receives or that is
 * exported, or that the function there returns. A config whose object cannot be told has computed properties.
 */
internal class ConfigTokens(text: String) {
    private val reading = ConfigObjectReader(text).read()
    private val tokens = reading.tokens
    private val syntax = PropertySyntax(tokens)

    fun first(key: String): ConfigSetting {
        val index = tokens.indices.firstOrNull {
            val startsProperty = syntax.startsProperty(it, tokens.indices) || tokens.hasPunctuationAt(it - 1, "{")
            startsProperty && syntax.isKey(it, key) && syntax.hasColonAfter(it, tokens.lastIndex)
        }
        return index?.let { classify(valueRange(it + 2, tokens.lastIndex)) } ?: ConfigSetting.Absent
    }

    fun within(block: ConfigSetting.Block, key: String): ConfigSetting {
        var depth = 0
        var setting: ConfigSetting = ConfigSetting.Absent
        for (index in block.interior) {
            if (depth == 0) setting = propertyAt(index, key, block.interior) ?: setting
            depth += depthChange(tokens[index])
        }
        return setting
    }

    fun topLevel(key: String): ConfigSetting = ofConfigObject(key) { ConfigSetting.Absent }

    fun ofConfig(key: String): ConfigSetting = ofConfigObject(key) { first(key) }

    private fun ofConfigObject(key: String, whenMissing: () -> ConfigSetting): ConfigSetting =
        when (val lookup = reading.lookup) {
            is ConfigObjectLookup.Found -> within(blockAt(lookup.opening), key)
            ConfigObjectLookup.Missing -> whenMissing()
            ConfigObjectLookup.Unidentified -> ConfigSetting.Computed
        }

    private fun propertyAt(index: Int, key: String, scope: IntRange): ConfigSetting? = when {
        !syntax.startsProperty(index, scope) -> null
        syntax.isSpreadAt(index, scope) -> ConfigSetting.Computed
        syntax.computedKeyEndAt(index, scope) != null -> computedProperty(index, key, scope)
        !syntax.isKey(index, key) -> null
        syntax.hasColonAfter(index, scope.last) -> classify(valueRange(index + 2, scope.last))
        syntax.isShorthandAt(index, scope) -> ConfigSetting.Computed
        else -> null
    }

    private fun computedProperty(open: Int, key: String, scope: IntRange): ConfigSetting? {
        val close = checkNotNull(syntax.computedKeyEndAt(open, scope))
        val name = (open + 1 until close).singleOrNull()?.let { ConfigLiterals.stringOf(tokens[it]) }
        return when {
            name == null -> ConfigSetting.Computed
            name == key -> classify(valueRange(close + 2, scope.last))
            else -> null
        }
    }

    private fun valueRange(start: Int, last: Int): IntRange {
        var depth = 0
        var end = start
        while (end <= last) {
            val token = tokens[end]
            if (depth == 0 && (token.isPunctuation(",") || depthChange(token) < 0)) break
            depth += depthChange(token)
            end++
        }
        return start until end
    }

    private fun classify(value: IntRange): ConfigSetting {
        val first = tokens.getOrNull(value.first)?.takeIf { !value.isEmpty() }
        val isObjectInArray = tokens.getOrNull(value.first + 1)?.isPunctuation("{") == true
        return when {
            first == null -> ConfigSetting.Computed
            first.isPunctuation("{") -> blockAt(value.first)
            first.isPunctuation("[") -> if (isObjectInArray) blockAt(value.first + 1) else ConfigSetting.Computed
            else -> ConfigLiterals.pathOf(value.map { tokens[it] }) ?: ConfigSetting.Computed
        }
    }

    private fun blockAt(open: Int): ConfigSetting.Block {
        val after = tokens.afterBalanced(open, "{", "}")
        return ConfigSetting.Block((open + 1) until maxOf(after - 1, open + 1))
    }

    private fun depthChange(token: SourceToken): Int = when {
        token.kind != TokenKind.PUNCTUATION -> 0
        token.text in openings -> 1
        token.text in closings -> -1
        else -> 0
    }
}
