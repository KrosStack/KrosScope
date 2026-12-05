package io.github.krosstack.kscope.analyzer.schema.web.output

import io.github.krosstack.kscope.analyzer.schema.lexing.SourceToken
import io.github.krosstack.kscope.analyzer.schema.lexing.TokenKind

private val reservedBindingNames = setOf(
    "arguments", "await", "break", "case", "catch", "class", "const", "continue", "debugger", "default", "delete",
    "do", "else", "enum", "eval", "export", "extends", "false", "finally", "for", "function", "if", "implements",
    "import", "in", "instanceof", "interface", "let", "new", "null", "package", "private", "protected", "public",
    "return", "static", "super", "switch", "this", "throw", "true", "try", "typeof", "var", "void", "while", "with",
    "yield",
)
private val defineConfigModules = setOf("vite", "rollup")

/**
 * Resolves a default identifier export only in scripts containing literal const declarations and named imports of
 * defineConfig. Every name is unique; the export follows its declaration. Any other syntax is unidentified,
 * including calls in literal values, aliases, writes, nested scopes and interpolated templates.
 */
internal class ConstantConfigParser(private val tokens: List<SourceToken>, private val text: String) {
    private val declarations = mutableMapOf<String, Int>()
    private var position = 0
    private var exported: Int? = null
    private var imported = false

    fun lookup(): ConfigObjectLookup {
        while (position < tokens.size) {
            val accepted = when {
                take(";") -> true
                takeIdentifier("const") -> declaration()
                takeIdentifier("import") -> importDeclaration()
                takeIdentifier("export") -> exportDeclaration()
                else -> false
            }
            if (!accepted) return ConfigObjectLookup.Unidentified
        }
        return exported?.let(ConfigObjectLookup::Found) ?: ConfigObjectLookup.Unidentified
    }

    private fun declaration(): Boolean {
        val name = name()?.takeUnless { it == "defineConfig" || it in declarations }
        val opening = if (name != null && take("=")) initializer() else null
        if (name == null || opening == null) return false
        declarations[name] = opening
        return terminated()
    }

    private fun initializer(): Int? {
        val wrapped = takeIdentifier("defineConfig")
        val startsObject = !wrapped || take("(")
        val opening = position
        val after = if (startsObject) LiteralConfigParser(tokens).objectAt(opening) else null
        if (after != null) position = after
        if (wrapped) take(",")
        return opening.takeIf { after != null && (!wrapped || take(")")) }
    }

    private fun importDeclaration(): Boolean {
        if (imported || !take("{") || !takeIdentifier("defineConfig")) return false
        take(",")
        val ending = take("}") && takeIdentifier("from")
        val token = tokens.getOrNull(position)?.takeIf { it.kind == TokenKind.STRING }
        val module = token?.let(ConfigLiterals::stringOf)
        imported = ending && module in defineConfigModules
        if (imported) position++
        return imported && terminated()
    }

    private fun exportDeclaration(): Boolean {
        val head = exported == null && takeIdentifier("default")
        val name = if (head) name() else null
        exported = name?.let(declarations::get)
        return exported != null && terminated()
    }

    private fun name(): String? {
        val token = tokens.getOrNull(position) ?: return null
        val isName = token.kind == TokenKind.IDENTIFIER && !token.text.startsWith('`')
        return token.text.takeIf { isName && it !in reservedBindingNames }?.also { position++ }
    }

    private fun terminated(): Boolean {
        if (take(";") || position == tokens.size) return true
        val gap = text.substring(tokens[position - 1].span.end, tokens[position].span.start)
        return gap.any { it in "\r\n\u2028\u2029" }
    }

    private fun takeIdentifier(name: String): Boolean {
        if (!tokens.hasIdentifierAt(position, name)) return false
        position++
        return true
    }

    private fun take(punctuation: String): Boolean {
        if (!tokens.hasPunctuationAt(position, punctuation)) return false
        position++
        return true
    }
}
