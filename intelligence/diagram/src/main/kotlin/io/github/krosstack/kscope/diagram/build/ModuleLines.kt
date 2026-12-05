package io.github.krosstack.kscope.diagram.build

import io.github.krosstack.kscope.diagram.DiagramEdge
import io.github.krosstack.kscope.diagram.DiagramNode
import io.github.krosstack.kscope.diagram.DiagramRequest
import io.github.krosstack.kscope.diagram.DrawnState
import io.github.krosstack.kscope.diagram.layers.LayerEdge
import io.github.krosstack.kscope.diagram.layers.LayerNode
import io.github.krosstack.kscope.diagram.layers.Layers

internal class ModuleLines(nodes: List<DiagramNode>, edges: List<DiagramEdge>, request: DiagramRequest) {
    private val production = edges.filter { !it.isTest && it.weakest < DrawnState.UNRESOLVED }.toSet()
    private val layering = Layers.of(
        nodes.map {
            LayerNode(it.id, it.label)
        },
        production.map { LayerEdge(it.from, it.to) },
    )
    private val marked = edges.map { edge ->
        val pair = LayerEdge(edge.from, edge.to)
        edge.copy(
            isCycle = edge in production && layering.isInCycle(pair),
            isShortcut = edge in production && pair in layering.shortcuts,
        )
    }
    val shortcuts = if (request.withShortcuts) 0 else marked.count { it.isShortcut }
    val testOnly = if (request.withTests) 0 else marked.count { it.isTest && it.weakest < DrawnState.UNRESOLVED }
    val drawn = marked.filter { edge ->
        when {
            edge.weakest >= DrawnState.UNRESOLVED -> request.withUnresolved
            edge.isCycle -> true
            edge.isTest -> request.withTests
            edge.isShortcut -> request.withShortcuts
            else -> true
        }
    }
}
