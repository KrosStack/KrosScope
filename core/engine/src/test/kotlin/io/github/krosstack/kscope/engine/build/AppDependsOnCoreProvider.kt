package io.github.krosstack.kscope.engine.build

import io.github.krosstack.kscope.model.Certainty
import io.github.krosstack.kscope.model.EvidenceClass
import io.github.krosstack.kscope.model.NodeRef
import io.github.krosstack.kscope.model.ProducerRef
import io.github.krosstack.kscope.model.RelationKind
import io.github.krosstack.kscope.model.Relationship
import io.github.krosstack.kscope.model.Resolution
import io.github.krosstack.kscope.model.Scope
import io.github.krosstack.kscope.spi.BuildModelProvider
import io.github.krosstack.kscope.spi.BuildModelRequest
import io.github.krosstack.kscope.spi.BuildModelResult

/** The structural model plus an edge that makes `:app` depend on `:core` when [dependsOnCore] is true. */
internal class AppDependsOnCoreProvider(
    private val delegate: StructuralBuildModelProvider = StructuralBuildModelProvider(),
    override val requiresTrust: Boolean = false,
) : BuildModelProvider {
    override val producer = ProducerRef("test.app-depends-on-core", "1")
    var dependsOnCore = true

    override fun provide(request: BuildModelRequest): BuildModelResult {
        val result = delegate.provide(request) as? BuildModelResult.Provided ?: return BuildModelResult.NotApplicable
        return if (dependsOnCore) result.withAppToCoreEdge() else result
    }

    private fun BuildModelResult.Provided.withAppToCoreEdge(): BuildModelResult.Provided {
        val modules = model.modules.associateBy { it.path }
        val edge = Relationship(
            from = NodeRef.OfModule(modules.getValue(":app").id),
            kind = RelationKind.DEPENDS_ON,
            subKind = null,
            resolution = Resolution.Resolved(NodeRef.OfModule(modules.getValue(":core").id), Certainty.EXACT),
            evidenceClass = EvidenceClass.BUILD_MODEL,
            site = null,
            scope = Scope(),
        )
        return copy(model = model.copy(dependencies = listOf(edge)))
    }
}
