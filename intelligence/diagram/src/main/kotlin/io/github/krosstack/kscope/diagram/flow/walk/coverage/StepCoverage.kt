package io.github.krosstack.kscope.diagram.flow.walk.coverage

import io.github.krosstack.kscope.diagram.flow.FlowArrow
import io.github.krosstack.kscope.diagram.flow.walk.WalkBox
import io.github.krosstack.kscope.diagram.flow.walk.WalkGraph
import io.github.krosstack.kscope.model.SymbolId

internal class StepCoverage {
    private val omitted = mutableSetOf<FlowArrow>()
    private val drawn = mutableSetOf<FlowArrow>()

    fun observe(graph: WalkGraph, keep: Set<String>) {
        val declarations = graph.boxes.associate { it.box.key to it.declaration.id }
        val kept = declarations.filterKeys { it in keep }.values.toSet()
        graph.boxes.filter { it.box.key in keep }.forEach { observe(it, kept) }
        graph.arrows.filter { it.arrow.from in keep }.forEach { edge ->
            val arrow = edge.arrow.copy(
                from = declarations.getValue(edge.arrow.from).value,
                to = declarations.getValue(edge.arrow.to).value,
            )
            if (edge.arrow.to in keep) drawn += arrow else omitted += arrow
        }
    }

    fun moreCalls(id: SymbolId): Int = omitted.count { it.from == id.value && it !in drawn }

    private fun observe(node: WalkBox, kept: Set<SymbolId>) {
        val steps = node.steps?.steps.orEmpty()
        steps.filter { it.target.id !in kept }.forEach { step ->
            omitted += FlowArrow(node.declaration.id.value, step.target.id.value, step.how)
        }
    }
}
