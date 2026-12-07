package io.github.krosstack.kscope.diagram.build

import io.github.krosstack.kscope.diagram.DiagramEdge
import io.github.krosstack.kscope.diagram.DiagramKind
import io.github.krosstack.kscope.diagram.DrawnState

internal object StructureEdges {
    fun merge(edges: List<DiagramEdge>, kind: DiagramKind): List<DiagramEdge> = edges.groupBy {
        Triple(it.from, if (kind == DiagramKind.COMPONENTS) it.label else "", it.to)
    }.values.map(::combine)

    fun order(edges: List<DiagramEdge>, ids: List<String>): List<DiagramEdge> {
        val positions = ids.withIndex().associate { it.value to it.index }
        return edges.sortedWith(compareBy({ positions[it.from] }, { positions[it.to] }, { it.label }))
    }

    private fun combine(edges: List<DiagramEdge>): DiagramEdge {
        val first = edges.minBy { it.label }
        val states = DrawnState.entries.associateWith { state -> edges.sumOf { it.byState[state] ?: 0 } }
            .filterValues { it > 0 }
        val evidence = mutableMapOf<String, Int>()
        for (edge in edges) {
            for ((key, count) in edge.byEvidence) evidence[key] = (evidence[key] ?: 0) + count
        }
        return first.copy(
            weakest = states.keys.max(),
            byState = states,
            byEvidence = evidence.toSortedMap(),
            isTest = edges.all { it.isTest },
        )
    }
}
