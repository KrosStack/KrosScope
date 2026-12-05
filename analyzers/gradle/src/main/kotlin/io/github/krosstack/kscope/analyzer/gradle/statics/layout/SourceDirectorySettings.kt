package io.github.krosstack.kscope.analyzer.gradle.statics.layout

import io.github.krosstack.kscope.analyzer.gradle.script.ScriptConditions
import io.github.krosstack.kscope.analyzer.gradle.script.everyCall
import io.github.krosstack.kscope.analyzer.gradle.script.isControlMarker
import io.github.krosstack.kscope.analyzer.gradle.script.positional
import io.github.krosstack.kscope.spi.worker.ScriptCall
import java.util.IdentityHashMap

internal data class DirectorySetting(
    val kind: String,
    val expressions: List<String>,
    val replaces: Boolean,
    val readable: Boolean = true,
)

/** A mention of a source directory operation (`srcDir`, `srcDirs`, `setSrcDirs`) in a name or in script text. */
internal val directoryMention = Regex("srcDir", RegexOption.IGNORE_CASE)

/** A mention in script text of an operation that changes source directories, `setRoot` included. */
internal val textMention = Regex("""srcDir|\bsetRoot\b""", RegexOption.IGNORE_CASE)
private val hiddenStatements = setOf("declaration", "unknown")
private const val SOURCE_SETS = "sourceSets"
private val blockStatements = setOf("dependsOn", "dependencies", "languageSettings")

/**
 * What the reader could not read: [certain] operations that name a source directory, and [possible] ones, statements
 * of a source-set block it does not model or calls on a `sourceSets` receiver, that may change directories.
 */
internal class UnreadOperations(val certain: List<ScriptCall>, val possible: List<ScriptCall>)
private val rootOperation = Regex("""(?:^|\.)(?:setRoot|root)$""")

internal class SourceDirectorySettings(private val conditions: ScriptConditions) {
    private val handled = IdentityHashMap<ScriptCall, MutableSet<String>>()
    private val hidden = mutableListOf<ScriptCall>()
    private val unknown = mutableListOf<ScriptCall>()

    val directoryMentions: Int get() = handled.entries.sumOf { (call, keys) ->
        keys.count { key -> directoryMention.containsMatchIn(key.ifEmpty { nameOf(call) }) }
    }

    fun read(call: ScriptCall, context: String? = null): List<DirectorySetting> {
        val assigned = call.assignments.mapNotNull { (key, value) ->
            val receiver = qualified(context, key)
            kindOf(receiver)?.let { kind ->
                handled.getOrPut(call, ::mutableSetOf).add(key)
                val conditional = call.assignedValues[key]?.let { conditions.contains(call, it.range) }
                    ?: conditions.contains(call)
                DirectorySetting(
                    kind,
                    listOf(value),
                    replaces = true,
                    readable = receiver == "$kind.srcDirs" && !conditional,
                )
            }
        }
        hidden += call.body.filter { it.isControlMarker() && it.name in hiddenStatements }
        val configured = call.body.flatMap { settingsOf(it, context) }
        val unordered = assigned.map { it.kind }.intersect(configured.map { it.kind }.toSet())
        return (assigned + configured).map { if (it.kind in unordered) it.copy(readable = false) else it }
    }

    fun unread(calls: List<ScriptCall>, blocks: List<ScriptCall>): UnreadOperations {
        val every = calls.everyCall()
        val certain = hidden + every.filter { call ->
            val keys = handled[call].orEmpty()
            (operatesOnDirectories(nameOf(call)) && "" !in keys) ||
                call.assignments.keys.any { operatesOnDirectories(it) && it !in keys } || call.hidesDirectory(keys)
        }
        val outside = every.filter { handled[it] == null && blocks.none { block -> block === it } && onSourceSets(it) }
        return UnreadOperations(certain, unknown + outside)
    }

    private fun ScriptCall.hidesDirectory(keys: Set<String>): Boolean {
        val passed = arguments.takeIf { "" !in keys }.orEmpty()
        val assigned = assignedValues.filterKeys { it !in keys }.values.map { it.value }
        return (passed + assigned).any { directoryMention.containsMatchIn(it.expression) }
    }

    private fun operatesOnDirectories(name: String): Boolean =
        directoryMention.containsMatchIn(name) || rootOperation.containsMatchIn(name)

    private fun settingsOf(call: ScriptCall, context: String?): List<DirectorySetting> {
        if (context == null && call.receiver == null && call.name in kinds) return nested(call)
        val receiver = qualified(context, call.receiver)
        val kind = kindOf(receiver)
        return when {
            kind != null -> listOf(settingOf(call, kind, receiver))

            call.receiver == null && call.name in blockStatements ->
                emptyList<DirectorySetting>().also { unknown += sourceKindCalls(call) }

            else -> read(call).map { it.copy(readable = false) }.also { unknown += unmodelled(call) }
        }
    }

    private fun settingOf(call: ScriptCall, kind: String, receiver: String?): DirectorySetting {
        handled.getOrPut(call, ::mutableSetOf).add("")
        val readable = supportedOperation(call, kind, receiver) && !conditions.contains(call)
        return DirectorySetting(kind, call.positional().map { it.expression }, call.name in setters, readable)
    }

    private fun supportedOperation(call: ScriptCall, kind: String, receiver: String?): Boolean =
        call.name in directoryCalls && receiver in setOf(kind, "$kind.srcDirs") &&
            call.body.isEmpty() && call.assignments.isEmpty() &&
            (call.name !in setOf("=", "+=") || receiver == "$kind.srcDirs") && readableArguments(call)

    private fun readableArguments(call: ScriptCall): Boolean = call.arguments.all { it.name == null } &&
        (call.name !in singleArgumentCalls || call.arguments.size == 1)

    private fun nested(call: ScriptCall): List<DirectorySetting> {
        val settings = read(call, call.name)
        return if (call.arguments.isEmpty() && !conditions.contains(call)) {
            settings
        } else {
            settings.map { it.copy(readable = false) } +
                DirectorySetting(call.name, emptyList(), replaces = false, readable = false)
        }
    }

    private fun qualified(context: String?, receiver: String?): String? =
        listOfNotNull(context, receiver).joinToString(".").takeIf { it.isNotEmpty() }

    private fun kindOf(receiver: String?): String? = receiver?.substringBefore('.')?.takeIf { it in kinds }

    internal companion object {
        val kinds = mapOf(
            "kotlin" to "kotlin",
            "java" to "java",
            "resources" to "resources",
            "res" to "android.res",
            "assets" to "android.assets",
            "aidl" to "aidl",
            "proto" to "proto",
            "sqldelight" to "sqldelight",
        )
        private val setters = setOf("setSrcDirs", "setFrom", "=")
        private val directoryCalls = setters + setOf("srcDir", "srcDirs", "from", "+=")
        private val singleArgumentCalls = setOf("setSrcDirs", "srcDir", "=", "+=")
    }
}

private fun nameOf(call: ScriptCall): String = listOfNotNull(call.receiver, call.name).joinToString(".")

private fun onSourceSets(call: ScriptCall): Boolean {
    val expressions = call.arguments.map { it.expression } + call.assignedValues.values.map { it.value.expression }
    return (expressions + call.receiver.orEmpty()).any { SOURCE_SETS in it }
}

private val kindWord = Regex(SourceDirectorySettings.kinds.keys.joinToString("|", """\b(?:""", """)\b"""))

private fun sourceKindCalls(block: ScriptCall): List<ScriptCall> = block.body.everyCall().filter {
    (it.receiver ?: it.name).substringBefore('.') in SourceDirectorySettings.kinds ||
        (it.isControlMarker() && it.name in hiddenStatements) ||
        it.arguments.any { argument -> kindWord.containsMatchIn(argument.expression) }
}

private fun unmodelled(call: ScriptCall): List<ScriptCall> = listOf(call).filterNot { it.isControlMarker() }
