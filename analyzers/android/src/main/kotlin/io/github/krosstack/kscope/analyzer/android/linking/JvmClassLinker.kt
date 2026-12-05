package io.github.krosstack.kscope.analyzer.android.linking

import io.github.krosstack.kscope.analyzer.android.AndroidArtifactTypes
import io.github.krosstack.kscope.model.Fact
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

/**
 * Answers the references from manifests, layouts and navigation graphs to classes by name. A class is looked up in the
 * module the reference is made in first, then in the modules that module depends on, nearest first. The name decides,
 * so the evidence is textual; the answer is exact when one class matches and probable when several declarations of
 * it exist, such as one per variant.
 */
internal class JvmClassLinker : BoundaryLinker {
    override val descriptor = ProducerDescriptor(
        producer = ProducerRef("kscope.android.jvm-class-linker", "0.1.9"),
        consumes = setOf(AndroidArtifactTypes.manifest, AndroidArtifactTypes.layout, AndroidArtifactTypes.navigation),
        capabilities = setOf(AnalyzerCapability.CONTRACT_ENDPOINTS),
        granularity = OwnershipKind.WORKSPACE,
    )

    override val namespaces: Set<String> = setOf(JvmClasses.NAMESPACE)

    override fun link(graph: GraphReader, sink: FactSink) {
        val references = graph.symbolicReferences(JvmClasses.NAMESPACE)
        if (references.isEmpty()) return
        val lookup = ClassLookup(graph)
        val facts = references.map { Fact.OfRelationship(lookup.answer(it)) }
        val owner = OwnershipUnit(OwnershipKind.WORKSPACE, "workspace")
        sink.accept(FactBatch(descriptor.producer, owner, Fingerprint(""), facts))
    }
}
