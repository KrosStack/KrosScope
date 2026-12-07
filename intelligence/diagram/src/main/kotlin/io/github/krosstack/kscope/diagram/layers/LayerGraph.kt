package io.github.krosstack.kscope.diagram.layers

internal class LayerGraph(nodes: Collection<LayerNode>, edges: Collection<LayerEdge>) {
    internal val nodes: List<LayerNode> = nodes.sortedWith(compareBy(LayerNode::name, LayerNode::key))
    internal val positions: Map<String, Int> = indexNodes()
    internal val edges: List<LayerEdge> = cleanEdges(edges)
    internal val successors: List<List<Int>> = collectSuccessors()
    internal val predecessors: List<List<Int>> = collectPredecessors()

    private fun indexNodes(): Map<String, Int> = buildMap {
        nodes.forEachIndexed { index, node ->
            require(put(node.key, index) == null) { "Duplicate node key: ${node.key}" }
        }
    }

    private fun cleanEdges(edges: Collection<LayerEdge>): List<LayerEdge> = edges
        .filter { it.from != it.to && it.from in positions && it.to in positions }
        .distinct()
        .sortedWith(compareBy({ positions.getValue(it.from) }, { positions.getValue(it.to) }))

    private fun collectSuccessors(): List<List<Int>> {
        val result = List(nodes.size) { mutableListOf<Int>() }
        for (edge in edges) result[positions.getValue(edge.from)].add(positions.getValue(edge.to))
        return result
    }

    private fun collectPredecessors(): List<List<Int>> {
        val result = List(nodes.size) { mutableListOf<Int>() }
        for (edge in edges) result[positions.getValue(edge.to)].add(positions.getValue(edge.from))
        return result
    }
}
