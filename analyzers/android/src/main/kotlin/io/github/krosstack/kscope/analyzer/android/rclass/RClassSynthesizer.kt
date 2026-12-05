package io.github.krosstack.kscope.analyzer.android.rclass

import io.github.krosstack.kscope.analyzer.android.AndroidArtifactTypes
import io.github.krosstack.kscope.analyzer.android.resources.ResourceFileReader
import io.github.krosstack.kscope.model.Artifact
import io.github.krosstack.kscope.model.Diagnostic
import io.github.krosstack.kscope.model.DiagnosticSeverity
import io.github.krosstack.kscope.model.Fact
import io.github.krosstack.kscope.model.FactBatch
import io.github.krosstack.kscope.model.Fingerprint
import io.github.krosstack.kscope.model.OwnershipKind
import io.github.krosstack.kscope.model.ProducerRef
import io.github.krosstack.kscope.model.ReasonCode
import io.github.krosstack.kscope.spi.AnalyzerCapability
import io.github.krosstack.kscope.spi.FactSink
import io.github.krosstack.kscope.spi.ProduceRequest
import io.github.krosstack.kscope.spi.ProducerDescriptor
import io.github.krosstack.kscope.spi.SurfaceSynthesizer
import io.github.krosstack.kscope.spi.SynthesisResult

/**
 * Makes the Java stub of `R` for each Android module with a namespace, from the documented naming rules of the
 * Android Gradle plugin, so that references to `R.string.app_name` bind. The stub holds the module's own resources, or
 * those of its dependencies as well when the build asks for transitive `R` classes. The unit is the whole workspace,
 * because the stub of a module depends on the resources of other modules and on the Gradle properties.
 */
internal class RClassSynthesizer : SurfaceSynthesizer {
    override val descriptor = ProducerDescriptor(
        producer = ProducerRef("kscope.android.r-class", "0.1.6"),
        consumes = AndroidArtifactTypes.resources + AndroidArtifactTypes.gradleProperties,
        capabilities = setOf(AnalyzerCapability.DECLARATIONS),
        granularity = OwnershipKind.WORKSPACE,
    )

    private val reader = ResourceFileReader()

    override fun synthesize(request: ProduceRequest, sink: FactSink): SynthesisResult {
        val unit = request.units.singleOrNull() ?: return SynthesisResult()
        val failures = mutableListOf<Fact>()
        val builder = RClassModuleBuilder(
            request.model,
            request.files,
            reader,
            unit.artifacts,
            onUnreadable = { failures += unreadable(it) },
        )
        val outcomes = request.model.modules.sortedBy { it.id.value }.mapNotNull(builder::outcomeOf)
        val facts = outcomes.flatMap { it.facts } + failures.distinct()
        sink.accept(FactBatch(descriptor.producer, unit.owner, Fingerprint(""), facts))
        return SynthesisResult(
            mapOf(unit.owner to outcomes.mapNotNull { it.source }),
            setOf(unit.owner).filterTo(mutableSetOf()) { failures.isNotEmpty() },
        )
    }

    private fun unreadable(artifact: Artifact) = Fact.OfDiagnostic(
        Diagnostic(
            DiagnosticSeverity.ERROR,
            ReasonCode("android.r.unreadable"),
            "${artifact.ref.path.value}: it could not be read; R synthesis is incomplete.",
            null,
        ),
    )
}
