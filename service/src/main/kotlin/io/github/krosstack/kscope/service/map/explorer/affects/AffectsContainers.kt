package io.github.krosstack.kscope.service.map.explorer.affects

import io.github.krosstack.kscope.model.Module
import io.github.krosstack.kscope.model.NodeRef
import io.github.krosstack.kscope.retrieval.ImpactEntry
import io.github.krosstack.kscope.retrieval.ImpactResult
import io.github.krosstack.kscope.service.map.explorer.ExplorerIndex

internal class AffectsContainers(private val index: ExplorerIndex) {
    private val modules = index.data.facts?.structure?.modules.orEmpty().associateBy { it.id }
    private val sourceSets = index.data.facts?.structure?.sourceSets.orEmpty().associateBy { it.id }

    fun collect(result: ImpactResult): List<AffectedModule> {
        val group = rule(result)
        return result.affected.mapNotNull { entry ->
            module(entry.node)?.let { it to entry }
        }.groupBy({ it.first }, { it.second }).flatMap { (module, entries) ->
            group(entries).map { (isTest, reached) ->
                AffectedModule(module, reached, isTest)
            }
        }
    }

    private fun rule(result: ImpactResult): (List<ImpactEntry>) -> Map<Boolean, List<ImpactEntry>> =
        if (result.roots.any { it is NodeRef.OfModule || it is NodeRef.OfSourceSet }) {
            AffectsProductionContainers(index, result.roots)::group
        } else {
            AffectsPathContainers(index)::group
        }

    private fun module(node: NodeRef): Module? = when (node) {
        is NodeRef.OfModule -> modules[node.id]
        is NodeRef.OfSourceSet -> sourceSets[node.id]?.module?.let(modules::get)
        is NodeRef.OfArtifact, is NodeRef.OfSymbol, is NodeRef.OfExternal -> null
    }
}
