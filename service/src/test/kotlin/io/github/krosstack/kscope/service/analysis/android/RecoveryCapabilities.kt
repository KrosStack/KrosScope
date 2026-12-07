package io.github.krosstack.kscope.service.analysis.android

import io.github.krosstack.kscope.analyzer.android.AndroidCapabilities
import io.github.krosstack.kscope.engine.CoreCapabilities
import io.github.krosstack.kscope.engine.build.StructuralBuildModelProvider
import io.github.krosstack.kscope.model.Certainty
import io.github.krosstack.kscope.model.EvidenceClass
import io.github.krosstack.kscope.model.NodeRef
import io.github.krosstack.kscope.model.ProducerRef
import io.github.krosstack.kscope.model.RelationKind
import io.github.krosstack.kscope.model.Relationship
import io.github.krosstack.kscope.model.Resolution
import io.github.krosstack.kscope.model.Scope
import io.github.krosstack.kscope.spi.ArtifactDetector
import io.github.krosstack.kscope.spi.BuildModelProvider
import io.github.krosstack.kscope.spi.BuildModelRequest
import io.github.krosstack.kscope.spi.BuildModelResult
import io.github.krosstack.kscope.spi.CapabilityRegistry
import io.github.krosstack.kscope.spi.FactProducer
import io.github.krosstack.kscope.spi.SurfaceSynthesizer

internal object RecoveryCapabilities {
    fun registry(
        synthesizer: SurfaceSynthesizer,
        consumer: FactProducer,
        detectors: List<ArtifactDetector> = AndroidCapabilities.detectors(),
        buildModelProvider: BuildModelProvider = modelProvider(),
    ) = CapabilityRegistry(
        detectors = CoreCapabilities.detectors() + detectors,
        buildModelProviders = listOf(buildModelProvider),
        synthesizers = listOf(synthesizer),
        producers = listOf(consumer),
    )

    private fun modelProvider() = object : BuildModelProvider {
        override val producer = ProducerRef("test.android-model", "1")
        override val requiresTrust = false

        override fun provide(request: BuildModelRequest): BuildModelResult {
            val result = StructuralBuildModelProvider().provide(request) as BuildModelResult.Provided
            val namespaces = mapOf(":app" to "sample.viewdroid.app", ":lib" to "sample.viewdroid.lib")
            val modules = result.model.modules.map { module ->
                module.copy(
                    androidNamespace = namespaces[module.path],
                    attributes = mapOf("android.buildFeatures.viewBinding" to "true"),
                )
            }
            val app = modules.single { it.path == ":app" }
            val library = modules.single { it.path == ":lib" }
            val dependency = Relationship(
                from = NodeRef.OfModule(app.id),
                kind = RelationKind.DEPENDS_ON,
                subKind = null,
                resolution = Resolution.Resolved(NodeRef.OfModule(library.id), Certainty.EXACT),
                evidenceClass = EvidenceClass.BUILD_MODEL,
                site = null,
                scope = Scope(sourceSet = result.model.sourceSets.first { it.module == app.id }.id),
                attributes = mapOf("configuration" to "implementation"),
            )
            return result.copy(model = result.model.copy(modules = modules, dependencies = listOf(dependency)))
        }
    }
}
