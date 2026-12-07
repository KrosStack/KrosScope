package io.github.krosstack.kscope.analyzer.jni.mangling

import io.github.krosstack.kscope.model.DescriptorSegment
import io.github.krosstack.kscope.model.ParsedSymbolId
import io.github.krosstack.kscope.model.Symbol
import io.github.krosstack.kscope.model.SymbolFlag
import io.github.krosstack.kscope.model.SymbolId

private const val JVM_NAME = "kotlin.jvm.JvmName"
private val qualifiedJvmNameAttributes = listOf(
    "annotation.kotlin.jvm.JvmName.name",
    "annotation.kotlin.jvm.JvmName.value",
)
private val jvmNameAttributes = qualifiedJvmNameAttributes + listOf(
    "annotation.JvmName.name",
    "annotation.JvmName.value",
)

private fun jvmNameAnnotations(symbol: Symbol): List<String> =
    symbol.attributes["annotations"].orEmpty().split(' ').filter { it.substringAfterLast('.') == "JvmName" }

private fun jvmNameKeys(annotations: List<String>): List<String> = when {
    JVM_NAME !in annotations -> emptyList()
    annotations.size == 1 -> jvmNameAttributes
    else -> qualifiedJvmNameAttributes
}

internal fun jvmNamingProblem(symbol: Symbol): String? {
    val annotations = jvmNameAnnotations(symbol)
    val keys = jvmNameKeys(annotations)
    return when {
        keys.any { symbol.attributes["$it.truncated"] == "true" } ->
            "jvm-name-truncated"

        ("JvmName" in annotations || (JVM_NAME in annotations && annotations.size > 1)) &&
            keys.none { it in symbol.attributes } ->
            "jvm-name-ambiguous"

        symbol.kind.id == "kotlin.function" && segmentsOf(symbol.id).none { it is DescriptorSegment.Type } ->
            "jvm-owner-unknown"

        else -> null
    }
}

private fun segmentsOf(id: SymbolId): List<DescriptorSegment> =
    (id.identity() as? ParsedSymbolId.Valid)?.identity?.descriptor?.segments.orEmpty()

private fun binaryName(packageName: List<String>, chain: List<String>): String =
    (packageName + chain.joinToString("$")).joinToString("/")

/**
 * Where the JVM puts a native method that a Kotlin `external` or a Java `native` declaration stands for: the candidate
 * classes and the method name. The members of a `companion object` live in the
 * companion class, or in the outer class when they are `@JvmStatic`, which Kotlin may also place in the companion,
 * so both are candidates there. A `@JvmName` renames the
 * method.
 */
internal class ExternalNames(val classes: List<ClassCandidate>, val method: String) {
    companion object {
        /** Null when the id of [symbol] is not a method of a workspace class. */
        fun of(symbol: Symbol, isInCompanion: Boolean): ExternalNames? {
            if (jvmNamingProblem(symbol) != null) return null
            val segments = segmentsOf(symbol.id)
            val method = segments.lastOrNull() as? DescriptorSegment.Method
            val packageName = segments.filterIsInstance<DescriptorSegment.Namespace>().map { it.name }
            val types = segments.filterIsInstance<DescriptorSegment.Type>().map { it.name }
            val owners = classCandidates(symbol, packageName, types, isInCompanion)
            return if (method == null || owners == null) {
                null
            } else {
                ExternalNames(owners, jvmNameOf(symbol) ?: method.name)
            }
        }

        private fun jvmNameOf(symbol: Symbol): String? = jvmNameKeys(jvmNameAnnotations(symbol))
            .firstNotNullOfOrNull { symbol.attributes[it]?.takeIf(String::isNotBlank) }

        private fun classCandidates(
            symbol: Symbol,
            packageName: List<String>,
            types: List<String>,
            isInCompanion: Boolean,
        ): List<ClassCandidate>? {
            if (types.isEmpty()) return null
            val own = ClassCandidate(binaryName(packageName, types), true)
            val outer = ClassCandidate(binaryName(packageName, types.dropLast(1)), true)
            return when {
                !isInCompanion || types.size < 2 -> listOf(own)
                SymbolFlag.STATIC in symbol.flags -> listOf(outer, ClassCandidate(own.binaryName, false))
                else -> listOf(own)
            }
        }
    }
}
