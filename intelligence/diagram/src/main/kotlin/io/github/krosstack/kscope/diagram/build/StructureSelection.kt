package io.github.krosstack.kscope.diagram.build

import io.github.krosstack.kscope.diagram.DiagramEdge
import io.github.krosstack.kscope.diagram.DiagramRequest

internal data class StructureSelection(val nodes: Set<String>, val selected: Set<String>, val group: String? = null) {
    companion object {
        fun choose(index: StructureIndex, edges: List<DiagramEdge>, request: DiagramRequest): StructureSelection? {
            if (request.node == null) return StructureSelection(index.ids.values.toSet(), emptySet())
            val roots = index.names.filter { request.node == it.first || request.node == it.second }
                .map { index.ids.getValue(it.first) }.toSet()
            return roots.takeIf { it.isNotEmpty() }?.let {
                StructureSelection(reach(it, edges, index, request), it)
            }
        }

        private fun reach(
            roots: Set<String>,
            edges: List<DiagramEdge>,
            index: StructureIndex,
            request: DiagramRequest,
        ): Set<String> {
            val nodes = index.ids.values.toSet()
            val traversable = edges.filter { it.to in nodes && (!it.isTest || request.withTests) }
            val neighbours = buildMap<String, MutableSet<String>> {
                for (edge in traversable) {
                    getOrPut(edge.from) { mutableSetOf() }.add(edge.to)
                    getOrPut(edge.to) { mutableSetOf() }.add(edge.from)
                }
            }
            val reached = roots.toMutableSet()
            var frontier = roots
            repeat(request.depth.coerceIn(0, nodes.size)) {
                frontier = frontier.flatMap { node -> neighbours[node].orEmpty() }
                    .filter { next -> reached.add(next) }
                    .toSet()
            }
            return reached
        }
    }
}
