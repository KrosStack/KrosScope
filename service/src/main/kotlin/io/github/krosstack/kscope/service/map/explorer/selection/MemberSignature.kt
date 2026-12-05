package io.github.krosstack.kscope.service.map.explorer.selection

import io.github.krosstack.kscope.service.map.explorer.declaration.ExplorerDeclaration

internal class MemberSignature(private val declaration: ExplorerDeclaration) {
    private val signature = declaration.symbol.signature.orEmpty()
    private val tokens by lazy { SignatureTokens(signature) }
    private val code by lazy { tokens.code() }

    fun rest(): String = when (declaration.symbol.kind.id.substringAfterLast('.')) {
        "function", "method", "constructor", "native-function" -> parameters()
        "property" -> propertyType()
        "field" -> fieldType()
        else -> ""
    }

    private fun parameters(): String {
        val parameters = declaration.name.parameterTypes
        if (parameters != null) return parameters.joinToString(", ", "(", ")")
        val name = if (declaration.name.name == "<init>") "constructor" else declaration.name.name
        val afterName = tokens.afterIdentifier(name)
        val open = code.indexOf('(', maxOf(afterName, 0))
        val close = closingParenthesis(open)
        return if (open >= 0 && close >= 0) signature.substring(open, close + 1) else ""
    }

    private fun closingParenthesis(open: Int): Int {
        var depth = 0
        val close = code.indices.drop(maxOf(open, 0)).firstOrNull { position ->
            when (code[position]) {
                '(' -> depth++
                ')' -> depth--
            }
            depth == 0
        }
        return close ?: -1
    }

    private fun propertyType(): String {
        val keyword = Regex("\\b(?:val|var)\\b").find(code)?.range?.last?.plus(1) ?: 0
        val colon = firstOutsideBrackets(':', keyword)
        val end = firstOutsideBrackets('=', colon + 1).takeIf { it >= 0 } ?: signature.length
        return if (colon >= 0) ": ${signature.substring(colon + 1, end).trim()}" else ""
    }

    private fun firstOutsideBrackets(target: Char, start: Int): Int {
        var depth = 0
        return (start until code.length).firstOrNull { position ->
            val character = code[position]
            when {
                character in "([<" -> depth++
                character in ")]" -> depth--
                character == '>' && code.getOrNull(position - 1) != '-' -> depth--
            }
            character == target && depth == 0
        } ?: -1
    }

    private fun fieldType(): String {
        val name = declaration.symbol.name
        val header = code.trimEnd()
        val prefix = header.takeIf { it.endsWith(name) }?.dropLast(name.length)?.trim().orEmpty()
        val words = prefix.split(Regex("\\s+"))
        val type = words.dropWhile { it in FIELD_MODIFIERS }.joinToString(" ")
        return type.takeIf { it.isNotEmpty() }?.let { ": $it" }.orEmpty()
    }

    private companion object {
        val FIELD_MODIFIERS = setOf("public", "protected", "private", "static", "final", "transient", "volatile")
    }
}
