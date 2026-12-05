package io.github.krosstack.kscope.analyzer.jni

import io.github.krosstack.kscope.analyzer.jni.mangling.JvmDescriptors
import io.github.krosstack.kscope.analyzer.jni.mangling.jvmNamingProblem
import io.github.krosstack.kscope.model.Diagnostic
import io.github.krosstack.kscope.model.DiagnosticSeverity
import io.github.krosstack.kscope.model.Fact
import io.github.krosstack.kscope.model.Platform
import io.github.krosstack.kscope.model.ReasonCode
import io.github.krosstack.kscope.model.Symbol
import io.github.krosstack.kscope.model.SymbolFlag
import io.github.krosstack.kscope.model.SymbolOrigin
import io.github.krosstack.kscope.spi.graph.GraphReader
import io.github.krosstack.kscope.spi.graph.SymbolQuery

private const val ALL = Int.MAX_VALUE
private val jvmPlatforms = setOf(Platform.JVM, Platform.ANDROID)

/** The declarations that stand for native methods: Kotlin `external` functions and Java `native` methods. */
internal class ExternalDeclarations(private val graph: GraphReader) {
    private val sourceSets = graph.structure().sourceSets.associateBy { it.id }
    private val targets = graph.structure().targets.associateBy { it.id }
    private val externals = graph.symbols(SymbolQuery(flag = SymbolFlag.EXTERNAL, limit = ALL))
        .filter { it.origin is SymbolOrigin.Source && it.kind.id in methodKinds && isOnJvm(it) }
        .sortedBy { it.id.value }

    fun contracts(): List<JniContract> = externals
        .mapNotNull { JniContract.of(it, isInCompanion(it)) }

    fun notes(): List<Fact> = externals.mapNotNull { symbol ->
        val problem = jvmNamingProblem(symbol)
        when {
            problem != null -> namingNote(symbol, problem)
            JvmDescriptors.of(symbol) == null -> parameterNote(symbol)
            else -> null
        }
    }

    private fun parameterNote(symbol: Symbol): Fact = Fact.OfDiagnostic(
        Diagnostic(
            DiagnosticSeverity.INFO,
            ReasonCode("jni.parameter-types-unresolved"),
            "JVM parameter types were not established; no long JNI name or exact binding can be inferred.",
            symbol.nameLocation ?: symbol.declaration,
        ),
    )

    private fun namingNote(symbol: Symbol, problem: String): Fact {
        val message = when (problem) {
            "jvm-name-truncated" -> "JVM name was truncated and was not analysed."
            "jvm-name-ambiguous" -> "JVM name annotation identity is ambiguous and was not analysed."
            else -> "JVM file owner is unknown and was not analysed."
        }
        return Fact.OfDiagnostic(
            Diagnostic(
                DiagnosticSeverity.INFO,
                ReasonCode("jni.$problem"),
                message,
                symbol.nameLocation ?: symbol.declaration,
            ),
        )
    }

    private fun isInCompanion(symbol: Symbol): Boolean {
        val owner = symbol.container?.let(graph::symbol)
        return owner?.kind?.id == "kotlin.object" && owner.signature.orEmpty().contains("companion")
    }

    private fun isOnJvm(symbol: Symbol): Boolean {
        val sourceSet = symbol.scope.sourceSet?.let(sourceSets::get)
        val platforms = sourceSet?.targets?.mapNotNull { targets[it]?.platform }.orEmpty()
        return symbol.kind.id.startsWith("java.") || platforms.isEmpty() || platforms.any { it in jvmPlatforms }
    }

    private companion object {
        val methodKinds = setOf("kotlin.function", "java.method")
    }
}
