package io.github.krosstack.kscope.service.map.explorer.tree

import io.github.krosstack.kscope.model.Module
import io.github.krosstack.kscope.model.RepoPath
import io.github.krosstack.kscope.service.map.artifactAt
import io.github.krosstack.kscope.service.map.sampleFacts
import io.github.krosstack.kscope.service.map.sourceSetOf
import io.github.krosstack.kscope.service.map.structureOf
import io.github.krosstack.kscope.service.map.tree.MapFacts

internal class ExplorerBuildRootsFixture {
    fun facts(modules: List<Module>): MapFacts {
        val sourceSets = modules.map { sourceSetOf(it, "main") }
        val structure = structureOf(modules, sourceSets)
        val template = structure.buildRoots.single()
        val roots = modules.map { it.buildRoot }.distinct().map { id ->
            template.copy(id = id, directory = RepoPath(id.value.substringAfter("//")))
        }
        return sampleFacts().copy(
            structure = structure.copy(buildRoots = roots),
            artifacts = sourceSets.mapIndexed { index, sourceSet -> artifactAt("source$index/Item.kt", sourceSet) },
            symbols = emptyList(),
            relationships = emptyList(),
        )
    }
}
