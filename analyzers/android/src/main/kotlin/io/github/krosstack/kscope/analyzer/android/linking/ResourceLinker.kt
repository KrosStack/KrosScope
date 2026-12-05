package io.github.krosstack.kscope.analyzer.android.linking

import io.github.krosstack.kscope.analyzer.android.AndroidArtifactTypes
import io.github.krosstack.kscope.analyzer.android.resources.ResourceSymbols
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
 * Answers the references of resources to resources. A reference is looked up in the module it is made in first, among
 * the source sets by the precedence of Android, then in the modules that module depends on, nearest first. It is
 * exact when one module provides the resource and probable when several do.
 */
internal class ResourceLinker : BoundaryLinker {
    override val descriptor = ProducerDescriptor(
        producer = ProducerRef("kscope.android.resource-linker", "0.1.9"),
        consumes = AndroidArtifactTypes.resources,
        capabilities = setOf(AnalyzerCapability.CONTRACT_ENDPOINTS),
        granularity = OwnershipKind.WORKSPACE,
    )

    override val namespaces: Set<String> = setOf(ResourceSymbols.NAMESPACE)

    override val inputProducers: Set<String> = setOf(
        "kscope.android.manifest",
        "kscope.android.resources",
        "kscope.compose.resources",
        "kscope.build.repository-module",
        "kscope.engine.coordinates",
        "kscope.engine.jvm-libraries",
    )

    override fun link(graph: GraphReader, sink: FactSink) {
        val references = graph.symbolicReferences(ResourceSymbols.NAMESPACE)
        if (references.isEmpty()) return
        val lookup = ResourceLookup(graph)
        val facts = references.map { Fact.OfRelationship(lookup.answer(it)) }
        val owner = OwnershipUnit(OwnershipKind.WORKSPACE, "workspace")
        sink.accept(FactBatch(descriptor.producer, owner, Fingerprint(""), facts))
    }
}
