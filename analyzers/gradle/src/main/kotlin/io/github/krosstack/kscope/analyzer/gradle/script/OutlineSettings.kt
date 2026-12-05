package io.github.krosstack.kscope.analyzer.gradle.script

import io.github.krosstack.kscope.model.TextRange
import io.github.krosstack.kscope.spi.worker.ScriptArgument
import io.github.krosstack.kscope.spi.worker.ScriptAssignment
import io.github.krosstack.kscope.spi.worker.ScriptCall
import io.github.krosstack.kscope.spi.worker.ScriptExpression

private val noPosition = TextRange(1, 1, 1, 1)
private val plainString = Regex("""^(?:"([^"\\$]*)"|'([^'\\]*)')$""")

/** The text of a string written without interpolation or escapes, or null for any other expression. */
internal fun unquote(raw: String): String? =
    plainString.matchEntire(raw.trim())?.groupValues?.let { it[1].ifEmpty { it[2] } }

/**
 * The raw text of a property of the block this call opens, however the DSL writes it: `name = value`,
 * `name(value)` or `name value`, or `name.set(value)`.
 */
internal fun ScriptCall.setting(name: String): String? {
    val property = assignments[name] ?: child(name)?.firstExpression()
    return property ?: body.firstOrNull { it.receiver == name && it.name == "set" }?.firstExpression()
}

internal fun ScriptCall.stringSetting(name: String): String? = setting(name)?.let(::unquote)

internal fun ScriptCall.settingArgument(name: String): ScriptArgument? = settingValue(name)?.value

internal fun ScriptCall.settingValue(name: String): ScriptAssignment? {
    val assigned = assignedValues[name]
    val called = body.mapNotNull { it.settingAssignment(name) }
    val latest = (listOfNotNull(assigned) + called).latestSettingValue()
    return latest ?: assignments[name]?.let { ScriptAssignment(ScriptArgument(null, null, it), range) }
}

internal fun List<ScriptAssignment>.latestSettingValue(): ScriptAssignment? {
    val position = compareBy<ScriptAssignment>({ it.range.startLine }, { it.range.startColumn })
    val latest = maxWithOrNull(position) ?: return null
    val tied = filter { position.compare(it, latest) == 0 }
    val values = tied.map { it.value.withoutPositions() }.distinct()
    return if (values.size == 1) {
        latest
    } else {
        latest.copy(value = latest.value.copy(literal = null, structure = ScriptExpression.Unknown))
    }
}

private fun ScriptCall.settingAssignment(target: String): ScriptAssignment? {
    val isSetting = (receiver == null && name == target) || (receiver == target && name == "set")
    val compound = receiver == target && name in setOf("+=", "-=", "*=", "/=", "%=")
    val argument = arguments.firstOrNull()?.takeIf { isSetting || compound } ?: return null
    val complete = !compound && !hasLambda && arguments.size == 1
    val value = if (complete) argument else argument.copy(literal = null, structure = ScriptExpression.Unknown)
    return ScriptAssignment(value, range)
}

private fun ScriptArgument.withoutPositions(): ScriptArgument =
    copy(name = null, expression = "", structure = structure.withoutPositions())

private fun ScriptExpression.withoutPositions(): ScriptExpression = when (this) {
    is ScriptExpression.Call -> copy(call = call.withoutPositions(), receiver = receiver?.withoutPositions())
    is ScriptExpression.Access -> copy(receiver = receiver?.withoutPositions())
    is ScriptExpression.Sequence -> copy(values = values.map { it.withoutPositions() })
    is ScriptExpression.Mapping -> copy(entries = entries.map { it.copy(structure = it.structure.withoutPositions()) })
    is ScriptExpression.Entry -> copy(key = key.withoutPositions(), value = value.withoutPositions())
    is ScriptExpression.Template -> copy(parts = parts.map { it.withoutPositions() })
    is ScriptExpression.Literal, ScriptExpression.Unknown -> this
}

private fun ScriptCall.withoutPositions(): ScriptCall = copy(
    arguments = arguments.map { it.copy(structure = it.structure.withoutPositions()) },
    body = body.map { it.withoutPositions() },
    range = noPosition,
    assignedValues = assignedValues.mapValues { (_, assigned) ->
        ScriptAssignment(assigned.value.copy(structure = assigned.value.structure.withoutPositions()), noPosition)
    },
)
