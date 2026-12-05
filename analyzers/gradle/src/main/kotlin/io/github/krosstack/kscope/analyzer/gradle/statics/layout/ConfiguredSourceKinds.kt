package io.github.krosstack.kscope.analyzer.gradle.statics.layout

import io.github.krosstack.kscope.analyzer.gradle.script.unquote
import io.github.krosstack.kscope.analyzer.gradle.statics.ScriptSource
import io.github.krosstack.kscope.analyzer.gradle.workspace.RepoPaths
import io.github.krosstack.kscope.model.Diagnostic
import io.github.krosstack.kscope.model.DiagnosticSeverity
import io.github.krosstack.kscope.model.ReasonCode
import io.github.krosstack.kscope.model.SourceRootKind
import io.github.krosstack.kscope.model.TextRange
import io.github.krosstack.kscope.spi.SourceRootConfiguration
import io.github.krosstack.kscope.spi.worker.ScriptCall

private class SourceDirectories(val sourceSet: String, val kind: String, val paths: List<String>?)

private val anywhere = TextRange(1, 1, 1, 1)

/**
 * The source kinds the scripts of a module clear. A script whose text names a source directory more often than the
 * directory operations the reader found hides one where the outline cannot show it, in a condition or an expression
 * it does not represent, and nothing is cleared.
 */
internal class ConfiguredSourceKinds(
    sources: List<ScriptSource>,
    private val directory: String,
    names: List<String>,
    private val textOf: (ScriptSource) -> String?,
) {
    private val unread = mutableListOf<ScriptCall>()
    private val possible = mutableListOf<ScriptCall>()
    private val declarations = sources.flatMap { source ->
        read(source, names)
    }.groupBy { it.first to it.second.kind }.mapNotNull { (key, changes) ->
        val settings = changes.map { it.second }
        declaration(key, settings)
    }

    fun attributes(): Map<String, String> = SourceRootConfiguration.attributes(
        declarations.filter { unread.isEmpty() && possible.isEmpty() && it.paths?.isEmpty() == true }
            .groupBy({ it.sourceSet }, { SourceRootKind(sourceKinds.getValue(it.kind)) }),
    )

    fun diagnostics(): List<Diagnostic> = declarations.filter { it.paths == null }.sortedBy {
        it.sourceSet + ":" + it.kind
    }.map { declaration ->
        val name = declaration.sourceSet
        val kind = sourceKinds.getValue(declaration.kind)
        Diagnostic(
            DiagnosticSeverity.WARNING,
            ReasonCode("gradle.static.source-directories-unresolved"),
            "Source set '$name' configures '$kind' directories; the configuration could not be read completely " +
                "because operation order, operations or directory values are unresolved without the build.",
            null,
        )
    } + (unread + possible.take(1).filter { clears() }).map {
        Diagnostic(
            DiagnosticSeverity.WARNING,
            ReasonCode("gradle.static.source-directories-unresolved"),
            "Source directory configuration could not be read outside an understood source set block.",
            null,
        )
    }

    private fun read(source: ScriptSource, names: List<String>): List<Pair<String, DirectorySetting>> {
        val reader = SourceDirectorySettings(source.conditions)
        val blocks = SourceDirectoryBlocks.of(source.calls, names)
        val settings = blocks.flatMap { block ->
            val changes = reader.read(block.statement)
            block.names.flatMap { name -> changes.map { name to it } }
        }
        val operations = reader.unread(source.calls, blocks.map { it.statement })
        unread += operations.certain
        possible += operations.possible
        val found = reader.directoryMentions
        val mentions = textOf(source)?.let { textMention.findAll(it).count() }
        if ((mentions ?: found) > found || (mentions == null && found > 0)) {
            unread += ScriptCall("unknown", null, emptyList(), emptyList(), emptyMap(), anywhere)
        }
        return settings
    }

    private fun clears(): Boolean = declarations.any { it.paths?.isEmpty() == true }

    private fun declaration(key: Pair<String, String>, settings: List<DirectorySetting>): SourceDirectories? {
        val resolved = settings.map { if (it.readable) paths(it.expressions) else null }
        if (null in resolved) return SourceDirectories(key.first, key.second, null)
        val replacement = settings.indexOfLast { it.replaces }
        return if (replacement < 0) {
            null
        } else {
            SourceDirectories(key.first, key.second, resolved.drop(replacement).filterNotNull().flatten().distinct())
        }
    }

    private fun paths(expressions: List<String>): List<String>? {
        val literals = expressions.map { literals(it) ?: return null }.flatten()
        val resolved = literals.map { RepoPaths.resolve(directory, it) }
        return resolved.filterNotNull().distinct().takeIf { null !in resolved }
    }

    private fun literals(expression: String): List<String>? {
        val text = expression.trim()
        val collection = collections.matchEntire(text)?.groupValues?.get(1)
        val contents = collection ?: text.takeIf { it.startsWith('[') && it.endsWith(']') }?.drop(1)?.dropLast(1)
        val values = if (contents == null) {
            listOf(unquote(text))
        } else {
            quoted.findAll(contents).map { unquote(it.value) }.toList()
        }
        val readable = contents == null || literalList.matches(contents)
        return values.filterNotNull().takeIf { readable && null !in values }
    }

    private companion object {
        const val LITERAL = """"[^"\\$]*"|'[^'\\$]*'"""
        val quoted = Regex(LITERAL)
        val literalList = Regex("""\s*(?:(?:$LITERAL)(?:\s*,\s*(?:$LITERAL))*\s*,?)?\s*""")
        val collections = Regex(
            """(?:listOf|setOf|arrayOf|files|emptyList|emptySet|emptyArray)\s*(?:<[^>()]*>)?\s*\((.*)\)""",
            RegexOption.DOT_MATCHES_ALL,
        )
        val sourceKinds = SourceDirectorySettings.kinds
    }
}
