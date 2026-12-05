package io.github.krosstack.kscope.service.analysis.android

import io.github.krosstack.kscope.model.ArtifactRef
import io.github.krosstack.kscope.model.FactBatch
import io.github.krosstack.kscope.spi.FactSink
import io.github.krosstack.kscope.spi.ProduceRequest
import io.github.krosstack.kscope.spi.SurfaceSynthesizer
import io.github.krosstack.kscope.spi.SynthesisResult
import io.github.krosstack.kscope.spi.WorkspaceFiles
import java.io.IOException

internal class ReadFailureSynthesizer(private val delegate: SurfaceSynthesizer, private val path: String) :
    SurfaceSynthesizer by delegate {
    var unreadable = false
    var calls = 0
        private set
    var batches: List<FactBatch> = emptyList()
        private set
    var failedReads: List<ArtifactRef> = emptyList()
        private set

    override fun synthesize(request: ProduceRequest, sink: FactSink): SynthesisResult {
        calls++
        batches = emptyList()
        failedReads = emptyList()
        val emitted = mutableListOf<FactBatch>()
        val files = object : WorkspaceFiles by request.files {
            override fun read(ref: ArtifactRef): ByteArray {
                if (unreadable && ref.path.value == path) {
                    failedReads = failedReads + ref
                    throw IOException("temporarily unavailable")
                }
                return request.files.read(ref)
            }
        }
        val sources = delegate.synthesize(request.copy(files = files)) { batch ->
            emitted += batch
            sink.accept(batch)
        }
        batches = emitted.toList()
        return sources
    }
}
