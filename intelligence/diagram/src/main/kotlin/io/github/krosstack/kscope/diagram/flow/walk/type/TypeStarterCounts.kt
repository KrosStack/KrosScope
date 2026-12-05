package io.github.krosstack.kscope.diagram.flow.walk.type

import io.github.krosstack.kscope.diagram.flow.FlowCounts
import io.github.krosstack.kscope.diagram.flow.walk.WalkGraph
import io.github.krosstack.kscope.model.SymbolId

internal class TypeStarterCounts {
    private val tests = mutableSetOf<SymbolId>()
    private val candidates = mutableSetOf<SymbolId>()
    private val drawn = mutableSetOf<SymbolId>()

    fun observe(graph: WalkGraph, keep: Set<String>) {
        tests += graph.testStarters
        candidates += graph.moreStarters
        graph.boxes.forEach { node ->
            if (node.box.key in graph.starters) candidates += node.sourceDeclarations
            if (node.box.key in keep) drawn += node.sourceDeclarations
        }
    }

    fun applyTo(counts: FlowCounts): FlowCounts = counts.copy(
        testStarters = tests.size,
        moreStarters = (candidates - tests - drawn).size,
    )
}
