package io.github.krosstack.kscope.diagram.layers

internal object PartOrder {
    internal fun of(graph: LayerGraph, parts: PartGraph, tops: IntArray): List<LayerPart> {
        val scores = scoreMembers(graph, parts)
        val memberOrder = compareByDescending<Int> { scores[it] }.thenBy { it }
        return parts.members.mapIndexed { part, members ->
            LayerPart(members.sortedWith(memberOrder).map { graph.nodes[it].key }, tops[part])
        }.sortedWith(compareBy({ it.top }, { graph.positions.getValue(it.members.first()) }))
    }

    internal fun backEdges(graph: LayerGraph, parts: PartGraph, ordered: List<LayerPart>): Set<LayerEdge> {
        val positions = IntArray(graph.nodes.size)
        for (part in ordered) {
            part.members.forEachIndexed { index, key -> positions[graph.positions.getValue(key)] = index }
        }
        return graph.edges.filter { edge ->
            val source = graph.positions.getValue(edge.from)
            val target = graph.positions.getValue(edge.to)
            parts.owners[source] == parts.owners[target] && positions[target] < positions[source]
        }.toSet()
    }

    private fun scoreMembers(graph: LayerGraph, parts: PartGraph): IntArray {
        val scores = IntArray(graph.nodes.size)
        for (source in graph.nodes.indices) {
            for (target in graph.successors[source]) {
                if (parts.owners[source] == parts.owners[target]) {
                    scores[source]++
                    scores[target]--
                }
            }
        }
        return scores
    }
}
