package io.github.krosstack.kscope.analyzer.gradle.statics.dependency

import io.github.krosstack.kscope.spi.worker.ScriptCall
import io.github.krosstack.kscope.spi.worker.ScriptExpression
import io.github.krosstack.kscope.spi.worker.ScriptLiteralKind

internal object NotationValues {
    private val mapConstructors = setOf("HashMap", "LinkedHashMap", "TreeMap")
    private val mapFactories = setOf("mapOf", "mutableMapOf", "hashMapOf", "linkedMapOf", "sortedMapOf", "emptyMap")
    private val collectionFactories = setOf(
        "listOf", "mutableListOf", "arrayListOf", "setOf", "mutableSetOf", "hashSetOf", "linkedSetOf", "sortedSetOf",
        "arrayOf", "listOfNotNull", "setOfNotNull", "emptyList", "emptySet",
    )

    fun string(expression: ScriptExpression): String? =
        (expression as? ScriptExpression.Literal)?.takeIf { it.kind == ScriptLiteralKind.STRING }?.value

    fun mapping(expression: ScriptExpression): Map<String, ScriptExpression>? = when (expression) {
        is ScriptExpression.Mapping -> expression.entries.takeIf { entries -> entries.all { it.name != null } }
            ?.associate { checkNotNull(it.name) to it.structure }

        is ScriptExpression.Call -> constructorMap(expression) ?: entries(expression)

        else -> null
    }

    fun strings(expression: ScriptExpression): List<String>? {
        val single = string(expression)
        val values = elements(expression)?.map(::string)
        return if (single != null) listOf(single) else values?.takeIf { null !in it }?.filterNotNull()
    }

    private fun elements(expression: ScriptExpression): List<ScriptExpression>? = when (expression) {
        is ScriptExpression.Sequence -> expression.values
        is ScriptExpression.Call -> factoryCall(expression, collectionFactories)?.arguments?.map { it.structure }
        else -> null
    }

    private fun factoryCall(expression: ScriptExpression.Call, factories: Set<String>): ScriptCall? {
        val isFactory = !expression.call.hasLambda && factoryName(expression) in factories
        return expression.call.takeIf { call ->
            isFactory && call.body.isEmpty() && call.assignments.isEmpty()
        }?.takeIf { call -> call.arguments.all { it.name == null } }
    }

    private fun factoryName(expression: ScriptExpression.Call): String? {
        val qualified = qualifiedName(expression) ?: return null
        val name = qualified.substringAfterLast('.')
        val namespace = qualified.substringBeforeLast('.', "")
        val packages = when (name) {
            "HashMap", "LinkedHashMap" -> setOf("java.util", "kotlin.collections")
            "TreeMap" -> setOf("java.util")
            "arrayOf" -> setOf("kotlin")
            else -> setOf("kotlin.collections")
        }
        return name.takeIf { namespace.isEmpty() || namespace in packages }
    }

    private fun qualifiedName(expression: ScriptExpression.Call): String? {
        val receiver = expression.receiver ?: return expression.call.name
        return if ('.' in expression.call.name) null else accessor(receiver)?.let { "$it.${expression.call.name}" }
    }

    private fun accessor(expression: ScriptExpression): String? {
        val access = expression as? ScriptExpression.Access ?: return null
        val receiver = access.receiver
        return if (receiver == null) access.name else accessor(receiver)?.let { "$it.${access.name}" }
    }

    private fun constructorMap(expression: ScriptExpression.Call): Map<String, ScriptExpression>? {
        val call = factoryCall(expression, mapConstructors)
        return call?.arguments?.singleOrNull()?.structure?.let(::mapping)
    }

    private fun entries(expression: ScriptExpression.Call): Map<String, ScriptExpression>? {
        val call = factoryCall(expression, mapFactories) ?: return null
        val pairs = call.arguments.map { argument ->
            val entry = argument.structure as? ScriptExpression.Entry
            entry?.key?.let(::string)?.let { it to entry.value }
        }
        return pairs.filterNotNull().takeIf { it.size == pairs.size }?.toMap()
    }
}
