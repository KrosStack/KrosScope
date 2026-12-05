package io.github.krosstack.kscope.diagram.dependency

import io.github.krosstack.kscope.diagram.fixture.SymbolWorld
import io.github.krosstack.kscope.diagram.fixture.dependsOn
import io.github.krosstack.kscope.model.Certainty
import io.github.krosstack.kscope.model.EvidenceClass
import io.github.krosstack.kscope.model.ModuleId
import io.github.krosstack.kscope.model.NodeRef
import io.github.krosstack.kscope.model.Relationship
import io.github.krosstack.kscope.model.SourceSet
import io.github.krosstack.kscope.model.SourceSetId
import io.github.krosstack.kscope.model.SourceSetRole

internal class DependencyWorld {
    val world = SymbolWorld()
    val app = ModuleId("alpha//:app")
    val other = ModuleId("alpha//:other")
    val support = ModuleId("alpha//:support")

    fun declare(
        from: ModuleId = app,
        to: NodeRef = NodeRef.OfModule(support),
        configuration: String? = null,
        sourceSet: SourceSetId? = null,
    ): Relationship {
        world.dependsOn(from, to, sourceSet, configuration)
        return world.relationships.last()
    }

    fun sourceSet(role: SourceSetRole): SourceSet {
        val sourceSet = SourceSet(
            SourceSetId("${app.value}/${role.name}"), app, role.name, role, emptyList(), emptyList(), emptyList(),
            emptyList(), EvidenceClass.BUILD_MODEL, Certainty.EXACT,
        )
        world.sourceSets += sourceSet
        return sourceSet
    }
}
