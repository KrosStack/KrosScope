package io.github.krosstack.kscope.analyzer.gradle.statics.dependency

import io.github.krosstack.kscope.spi.worker.ScriptCall
import io.github.krosstack.kscope.spi.worker.ScriptExpression

private data class WrittenPath(val path: String, val fromRoot: Boolean)

private val rootDirectories = setOf("rootDir", "rootProject.rootDir", "rootProject.projectDir", "project.rootDir")
private val projectDirectories = setOf("projectDir", "project.projectDir")

internal object FileNotations {
    fun parse(expression: ScriptExpression): List<DeclaredFile>? {
        val value = (expression as? ScriptExpression.Call)?.takeIf { it.receiver == null } ?: return null
        return when (value.call.name) {
            "files" -> if (value.call.hasLambda) emptyList() else literalFiles(value.call)
            "fileTree" -> listOfNotNull(treeOf(value.call))
            else -> null
        }
    }

    private fun literalFiles(call: ScriptCall): List<DeclaredFile> {
        if (call.body.isNotEmpty() || call.assignments.isNotEmpty()) return emptyList()
        val files = call.arguments.map { argument ->
            pathOf(argument.structure)?.let { fileOf(it, tree = false) }
        }
        return files.filterNotNull().takeIf { null !in files }.orEmpty()
    }

    private fun treeOf(call: ScriptCall): DeclaredFile? {
        val named = treeArguments(call)?.takeIf { values ->
            values.keys.all { it in setOf("dir", "include", "exclude") }
        } ?: return null
        val directory = named["dir"]?.let(::pathOf)
        val patterns = TreeFilters.of(named, call)
        return if (directory == null || patterns == null) null else fileOf(directory, tree = true, patterns)
    }

    private fun treeArguments(call: ScriptCall): Map<String, ScriptExpression>? {
        val arguments = call.arguments
        return if (arguments.all { it.name != null }) {
            arguments.associate { checkNotNull(it.name) to it.structure }
        } else {
            arguments.singleOrNull()?.structure?.let { NotationValues.mapping(it) ?: mapOf("dir" to it) }
        }
    }

    private fun pathOf(expression: ScriptExpression): WrittenPath? = when (expression) {
        is ScriptExpression.Template -> templatePath(expression)
        else -> NotationValues.string(expression)?.let { WrittenPath(it, fromRoot = false) }
    }

    private fun templatePath(expression: ScriptExpression.Template): WrittenPath? {
        val parts = expression.parts.dropWhile { NotationValues.string(it) == "" }
        val directory = parts.firstOrNull()?.let(::accessor)
        val anchored = directory in rootDirectories || directory in projectDirectories
        val tail = parts.drop(1).map(NotationValues::string)
        val path = tail.filterNotNull().joinToString("")
        val readable = anchored && null !in tail && path.startsWith('/')
        return WrittenPath(path.removePrefix("/"), directory in rootDirectories).takeIf { readable }
    }

    private fun accessor(expression: ScriptExpression): String? {
        val access = expression as? ScriptExpression.Access ?: return null
        val receiver = access.receiver
        return if (receiver == null) access.name else accessor(receiver)?.let { "$it.${access.name}" }
    }

    private fun fileOf(written: WrittenPath, tree: Boolean, patterns: TreePatterns? = null): DeclaredFile? {
        val readable = written.path.isNotEmpty() && '\\' !in written.path
        return DeclaredFile(
            written.path,
            written.fromRoot,
            tree,
            patterns?.include.orEmpty(),
            patterns?.exclude.orEmpty(),
        ).takeIf { readable }
    }
}
