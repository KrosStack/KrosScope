package io.github.krosstack.kscope.service.analysis.android

import io.github.krosstack.kscope.model.ArtifactCategory
import io.github.krosstack.kscope.model.ArtifactType
import io.github.krosstack.kscope.model.OwnershipKind
import io.github.krosstack.kscope.model.ProducerRef
import io.github.krosstack.kscope.spi.AnalyzerCapability
import io.github.krosstack.kscope.spi.FactProducer
import io.github.krosstack.kscope.spi.FactSink
import io.github.krosstack.kscope.spi.ProduceRequest
import io.github.krosstack.kscope.spi.ProducerDescriptor
import io.github.krosstack.kscope.spi.SyntheticSource

internal class SyntheticSourceRecorder : FactProducer {
    override val descriptor = ProducerDescriptor(
        ProducerRef("test.synthetic-sources", "1"),
        setOf(ArtifactType("kotlin.source", ArtifactCategory.SOURCE)),
        setOf(AnalyzerCapability.DECLARATIONS),
        OwnershipKind.SOURCE_SET,
    )
    var sources: List<SyntheticSource> = emptyList()
        private set
    val paths: List<String> get() = sources.map { it.virtualPath }.sorted()

    override fun produce(request: ProduceRequest, sink: FactSink) {
        sources = request.syntheticSources.toList()
    }
}
