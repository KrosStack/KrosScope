package io.github.krosstack.kscope.analyzer.gradle.statics.plugin

import io.github.krosstack.kscope.analyzer.gradle.mapping.ComposeResourceAttributes
import io.github.krosstack.kscope.analyzer.gradle.script.blocks
import io.github.krosstack.kscope.analyzer.gradle.script.settingArgument
import io.github.krosstack.kscope.analyzer.gradle.statics.ScriptDiagnostics
import io.github.krosstack.kscope.analyzer.gradle.statics.ScriptSource
import io.github.krosstack.kscope.model.Diagnostic
import io.github.krosstack.kscope.spi.worker.ScriptArgument
import io.github.krosstack.kscope.spi.worker.ScriptCall
import io.github.krosstack.kscope.spi.worker.ScriptExpression
import io.github.krosstack.kscope.spi.worker.ScriptLiteralKind

internal data class ComposeResourceSettings(
    val attributes: Map<String, String>,
    val unresolved: Map<String, String>,
    val problems: List<Diagnostic>,
)

private val plainInteger = Regex("""\d+""")

internal object ComposeResourceReader {
    private class Setting(val argument: ScriptArgument, val source: ScriptSource, val call: ScriptCall)

    fun read(ids: Set<String>, sources: List<ScriptSource>, project: ProjectGroup): ComposeResourceSettings {
        if (ComposeResourceAttributes.PLUGIN_ID !in ids) {
            return ComposeResourceSettings(emptyMap(), emptyMap(), emptyList())
        }
        val blocks = sources.flatMap { source -> resourceBlocks(source.calls).map { source to it } }
        val pkg = setting(blocks, "packageOfResClass")
        val visibility = setting(blocks, "publicResClass")
        val group = group(sources)
        val values = listOf(
            ComposeResourceAttributes.PACKAGE to pkg,
            ComposeResourceAttributes.PUBLIC to visibility,
            ComposeResourceAttributes.GROUP to group,
        )
        val unresolved = values.filter { (name, value) -> value != null && literal(name, value.argument) == null }
        val attributes = ComposeResourceAttributes.of(
            packageOfResClass = pkg?.argument?.let { literal(ComposeResourceAttributes.PACKAGE, it) },
            isPublic = visibility?.argument?.let {
                literal(
                    ComposeResourceAttributes.PUBLIC,
                    it,
                )?.toBooleanStrictOrNull()
            },
            group = if (group == null) {
                project.defaultGroup()
            } else {
                literal(
                    ComposeResourceAttributes.GROUP,
                    group.argument,
                )
            },
        )
        val problems = diagnostics(unresolved)
        return ComposeResourceSettings(
            attributes,
            unresolved.associate { it.first to ScriptDiagnostics.VALUE_NOT_ANALYSED },
            problems,
        )
    }

    private fun diagnostics(unresolved: List<Pair<String, Setting?>>): List<Diagnostic> =
        unresolved.map { (name, value) ->
            val setting = checkNotNull(value)
            ScriptDiagnostics.valueNotAnalysed(name, setting.argument.expression, setting.source.location(setting.call))
        }

    private fun literal(name: String, argument: ScriptArgument): String? {
        val literal =
            argument.structure as? ScriptExpression.Literal ?: return null
        return literal.value.takeIf { literal.kind in kindsOf(name) && plainSpelling(literal) }
    }

    private fun plainSpelling(literal: ScriptExpression.Literal): Boolean =
        literal.kind != ScriptLiteralKind.NUMBER || plainInteger.matches(literal.value)

    private fun kindsOf(name: String): Set<ScriptLiteralKind> = when (name) {
        ComposeResourceAttributes.PUBLIC -> setOf(ScriptLiteralKind.BOOLEAN)
        ComposeResourceAttributes.GROUP -> ScriptLiteralKind.entries.toSet()
        else -> setOf(ScriptLiteralKind.STRING)
    }

    private fun setting(blocks: List<Pair<ScriptSource, ScriptCall>>, name: String): Setting? =
        blocks.mapNotNull { (source, call) ->
            call.settingArgument(
                name,
            )?.let { Setting(it, source, call) }
        }.lastOrNull()

    private fun resourceBlocks(calls: List<ScriptCall>): List<ScriptCall> {
        val dotted = calls.filter { it.name == "resources" && it.receiver == "compose" }
        val nested = calls.blocks("compose").flatMap { block -> block.body.filter { it.name == "resources" } }
        return (dotted + nested).sortedWith(compareBy({ it.range.startLine }, { it.range.startColumn }))
    }

    private fun group(sources: List<ScriptSource>): Setting? = sources.flatMap { source ->
        source.calls.filter {
            (it.name == "=" && it.receiver == "group") || (it.name == "group" && it.receiver == null)
        }
            .mapNotNull { call -> call.arguments.firstOrNull()?.let { Setting(it, source, call) } }
    }.lastOrNull()
}
