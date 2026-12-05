package io.github.krosstack.kscope.engine.pipeline.scopes

import io.github.krosstack.kscope.engine.build.StructuralBuildModelProvider
import io.github.krosstack.kscope.model.Certainty
import io.github.krosstack.kscope.model.Fact
import io.github.krosstack.kscope.model.NodeRef
import io.github.krosstack.kscope.model.ProducerRef
import io.github.krosstack.kscope.model.RelationKind
import io.github.krosstack.kscope.model.Resolution
import io.github.krosstack.kscope.model.Samples
import io.github.krosstack.kscope.model.Scope
import io.github.krosstack.kscope.model.VariantId
import io.github.krosstack.kscope.spi.BuildModelProvider
import io.github.krosstack.kscope.spi.BuildModelRequest
import io.github.krosstack.kscope.spi.BuildModelResult

internal class VariantModelProvider : BuildModelProvider {
    override val producer = ProducerRef("test.variant-model", "1")
    override val requiresTrust = false

    override fun provide(request: BuildModelRequest): BuildModelResult {
        val provided = StructuralBuildModelProvider().provide(request) as BuildModelResult.Provided
        val script = request.artifacts.single { it.type.id == "gradle.build-script" }
        val variants = request.files.read(script.ref).decodeToString().split(',').map(::VariantId)
        val sourceSets = provided.model.sourceSets.map { it.copy(variants = variants) }
        val edge = Samples.relationship.copy(
            from = NodeRef.OfModule(sourceSets.single().module),
            kind = RelationKind.DEPENDS_ON,
            resolution = Resolution.Resolved(NodeRef.OfExternal("maven:example:library"), Certainty.EXACT),
            scope = Scope(sourceSets.single().id),
        )
        val definitions = variants.map { Samples.variant.copy(id = it, module = sourceSets.single().module) }
        return provided.copy(
            model = provided.model.copy(variants = definitions, sourceSets = sourceSets, dependencies = listOf(edge)),
            facts = listOf(Fact.OfSymbolicReference(Samples.symbolicReference.copy(scope = edge.scope))),
        )
    }
}
