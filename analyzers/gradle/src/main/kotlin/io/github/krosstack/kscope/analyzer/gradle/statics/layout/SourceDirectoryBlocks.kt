package io.github.krosstack.kscope.analyzer.gradle.statics.layout

import io.github.krosstack.kscope.spi.worker.ScriptCall
import io.github.krosstack.kscope.spi.worker.ScriptExpression

internal class SourceDirectoryBlock(val names: List<String>, val statement: ScriptCall)

internal object SourceDirectoryBlocks {
    private val scopes = setOf("kotlin", "android", "androidLibrary", "java")
    private val everySet = setOf("all", "configureEach")
    private val unsupported = setOf("named", "matching", "withType", "forEach", "each", "whenObjectAdded")
    private val listFactories = setOf("listOf", "setOf", "arrayOf")
    private val lookups = setOf("getByName", "named", "findByName")

    fun of(calls: List<ScriptCall>, names: List<String>, acrossSets: Boolean = true): List<SourceDirectoryBlock> =
        calls.flatMap { call ->
            when {
                call.receiver == "sourceSets" && appliesToAll(call) ->
                    listOfNotNull(SourceDirectoryBlock(names, call).takeIf { acrossSets })

                call.receiver == null && call.name == "sourceSets" -> inContainer(call, names, acrossSets)

                call.receiver == null && call.name in scopes -> of(call.body, names, acrossSets && call.name == "java")

                else -> emptyList()
            }
        }

    private fun inContainer(call: ScriptCall, names: List<String>, acrossSets: Boolean): List<SourceDirectoryBlock> =
        call.body.flatMap { statement ->
            if (statement.receiver == null && appliesToAll(statement)) {
                listOfNotNull(SourceDirectoryBlock(names, statement).takeIf { acrossSets })
            } else {
                SourceSetBlocks.blocksOf(statement).mapNotNull { block ->
                    block.statement?.takeIf { it.receiver == null && it.name !in unsupported && selectsPlainly(it) }
                        ?.let { SourceDirectoryBlock(listOf(block.name), it) }
                }
            }
        }

    private fun selectsPlainly(statement: ScriptCall): Boolean = statement.name != "configure" ||
        (statement.arguments.singleOrNull()?.structure as? ScriptExpression.Call)
            ?.takeIf { it.receiver == null && it.call.name in listFactories }
            ?.call?.arguments?.all { namesSourceSet(it.structure) } == true

    private fun namesSourceSet(expression: ScriptExpression): Boolean = when (expression) {
        is ScriptExpression.Call -> expression.receiver == null && isLiteralLookup(expression.call)
        else -> false
    }

    private fun isLiteralLookup(call: ScriptCall): Boolean =
        call.name in lookups && call.arguments.singleOrNull()?.structure is ScriptExpression.Literal

    private fun appliesToAll(call: ScriptCall): Boolean = call.name in everySet && call.arguments.isEmpty() &&
        (call.hasLambda || call.body.isNotEmpty() || call.assignments.isNotEmpty())
}
