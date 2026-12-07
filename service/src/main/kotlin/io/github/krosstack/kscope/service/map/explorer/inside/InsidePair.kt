package io.github.krosstack.kscope.service.map.explorer.inside

import io.github.krosstack.kscope.diagram.layers.LayerEdge
import io.github.krosstack.kscope.diagram.relation.RelationFacts
import io.github.krosstack.kscope.service.map.explorer.tree.ExplorerBranch

internal data class InsidePair(
    val from: ExplorerBranch,
    val to: ExplorerBranch,
    val positions: List<Int>,
    val facts: RelationFacts,
) {
    fun edge(): LayerEdge = LayerEdge(from.id, to.id)
}
