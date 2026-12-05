package io.github.krosstack.kscope.diagram.layers

import java.util.BitSet

internal object PartReach {
    internal fun shortcuts(graph: LayerGraph, parts: PartGraph): Set<LayerEdge> {
        val reachable = Array(parts.members.size) { BitSet() }
        val indirect = Array(parts.members.size) { BitSet() }
        for (part in parts.order.asReversed()) {
            for (target in parts.below[part]) indirect[part].or(reachable[target])
            reachable[part].or(indirect[part])
            for (target in parts.below[part]) reachable[part].set(target)
        }
        return graph.edges.filter { edge ->
            val source = parts.owners[graph.positions.getValue(edge.from)]
            val target = parts.owners[graph.positions.getValue(edge.to)]
            source != target && indirect[source][target]
        }.toSet()
    }
}
