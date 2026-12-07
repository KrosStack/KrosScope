package io.github.krosstack.kscope.analyzer.jni

import io.github.krosstack.kscope.model.FactBatch
import io.github.krosstack.kscope.model.Fingerprint
import io.github.krosstack.kscope.model.OwnershipKind
import io.github.krosstack.kscope.model.OwnershipUnit
import io.github.krosstack.kscope.model.ProducerRef
import io.github.krosstack.kscope.spi.AnalyzerCapability
import io.github.krosstack.kscope.spi.BoundaryLinker
import io.github.krosstack.kscope.spi.FactSink
import io.github.krosstack.kscope.spi.ProducerDescriptor
import io.github.krosstack.kscope.spi.graph.GraphReader

internal const val DEFINITION_NOT_FOUND = "jni.definition-not-found"
internal const val NATIVE_SIDE_NOT_ANALYSED = "jni.native-side-not-analysed"

/**
 * Joins every Kotlin `external` function and Java `native` method to the C, C++ or Rust function that implements it.
 * The name of that function follows from the declaration by the JNI specification, so each declaration gets a contract
 * symbol with the mangled name, and the contract is bound to the native definitions of the workspace by name, in
 * whichever repository they are. A definition makes the binding exact and a prototype alone makes it probable when
 * all JVM parameter types are established; otherwise every binding is at most probable. A
 * workspace with native sources and no function of that name leaves it unresolved, because the function may be
 * registered at run time; a workspace without native sources says that the native side was not looked at.
 */
internal class JniLinker : BoundaryLinker {
    override val descriptor = ProducerDescriptor(
        producer = ProducerRef("kscope.jni.linker", "0.2.9"),
        consumes = NativeArtifactTypes.sources,
        capabilities = setOf(AnalyzerCapability.CONTRACT_ENDPOINTS),
        granularity = OwnershipKind.WORKSPACE,
    )

    override fun link(graph: GraphReader, sink: FactSink) {
        val declarations = ExternalDeclarations(graph)
        val contracts = declarations.contracts()
        val notes = declarations.notes()
        if (contracts.isEmpty() && notes.isEmpty()) return
        val natives = NativeFunctions(graph)
        val overloaded = contracts.groupBy { it.shortName }.filterValues { it.size > 1 }.keys
        val facts = contracts.flatMap { contract ->
            val contractFacts = ContractFacts(contract)
            contractFacts.facts() + natives.bindings(contract, contractFacts.symbolId, contract.shortName in overloaded)
        } + notes
        val owner = OwnershipUnit(OwnershipKind.WORKSPACE, "workspace")
        sink.accept(FactBatch(descriptor.producer, owner, Fingerprint(""), facts))
    }
}
