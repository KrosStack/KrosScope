package io.github.krosstack.kscope.analyzer.schema.proto

import io.github.krosstack.kscope.model.Certainty
import io.github.krosstack.kscope.model.ModuleId
import io.github.krosstack.kscope.model.NodeRef
import io.github.krosstack.kscope.model.RelationKind
import io.github.krosstack.kscope.model.Resolution
import io.github.krosstack.kscope.spi.BuildModel

internal class ProtoModuleInputs(model: BuildModel) {
    private val sourceSets = model.sourceSets.associate { it.id to it.module }
    private val dependencies = model.dependencies.mapNotNull { edge ->
        val resolution = edge.resolution as? Resolution.Resolved
        val source = moduleOf(edge.from)
        val target = resolution?.target?.let(::moduleOf)
        val isExactDependency = edge.kind == RelationKind.DEPENDS_ON && resolution?.certainty == Certainty.EXACT
        if (isExactDependency && source != null && target != null) {
            source to target
        } else {
            null
        }
    }.groupBy({ it.first }, { it.second })

    fun of(module: ModuleId): Set<ModuleId> {
        val reached = linkedSetOf(module)
        val pending = ArrayDeque(listOf(module))
        while (pending.isNotEmpty()) {
            dependencies[pending.removeFirst()].orEmpty().filter(reached::add).forEach(pending::addLast)
        }
        return reached
    }

    private fun moduleOf(node: NodeRef): ModuleId? = when (node) {
        is NodeRef.OfModule -> node.id
        is NodeRef.OfSourceSet -> sourceSets[node.id]
        is NodeRef.OfArtifact, is NodeRef.OfExternal, is NodeRef.OfSymbol -> null
    }
}
