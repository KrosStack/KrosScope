package io.github.krosstack.kscope.engine.pipeline.synthesis

import io.github.krosstack.kscope.engine.RecordingSynthesizer
import io.github.krosstack.kscope.model.Diagnostic
import io.github.krosstack.kscope.model.DiagnosticSeverity
import io.github.krosstack.kscope.model.Fact
import io.github.krosstack.kscope.model.FactBatch
import io.github.krosstack.kscope.model.Fingerprint
import io.github.krosstack.kscope.model.ReasonCode
import io.github.krosstack.kscope.spi.FactSink
import io.github.krosstack.kscope.spi.ProduceRequest
import io.github.krosstack.kscope.spi.SurfaceSynthesizer
import io.github.krosstack.kscope.spi.SynthesisResult

internal class IncompleteSynthesizer : SurfaceSynthesizer {
    private val delegate = RecordingSynthesizer("test.incomplete")
    override val descriptor = delegate.descriptor
    var failing = false
    var failure = "unreadable input"

    override fun synthesize(request: ProduceRequest, sink: FactSink): SynthesisResult {
        val result = delegate.synthesize(request, sink)
        if (!failing) return result
        val owner = request.units.first { it.module?.path == ":app" }.owner
        val diagnostic = Fact.OfDiagnostic(
            Diagnostic(DiagnosticSeverity.ERROR, ReasonCode("test.unreadable"), failure, null),
        )
        sink.accept(FactBatch(descriptor.producer, owner, Fingerprint(""), listOf(diagnostic)))
        return result.copy(
            sourcesByOwner = result.sourcesByOwner + (owner to emptyList()),
            incompleteOwners = setOf(owner),
        )
    }
}
