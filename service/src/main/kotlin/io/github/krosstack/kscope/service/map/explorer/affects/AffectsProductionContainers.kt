package io.github.krosstack.kscope.service.map.explorer.affects

import io.github.krosstack.kscope.model.NodeRef
import io.github.krosstack.kscope.retrieval.ImpactEntry
import io.github.krosstack.kscope.service.map.explorer.ExplorerIndex

internal class AffectsProductionContainers(index: ExplorerIndex, roots: List<NodeRef>) {
    private val production = index.productionDependencies.entries(roots)

    fun group(entries: List<ImpactEntry>): Map<Boolean, List<ImpactEntry>> = entries.map { entry ->
        production[entry.node] ?: entry
    }.groupBy { it.node !in production }
}
