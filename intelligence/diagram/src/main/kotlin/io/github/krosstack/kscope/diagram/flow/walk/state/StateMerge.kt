package io.github.krosstack.kscope.diagram.flow.walk.state

import io.github.krosstack.kscope.diagram.flow.FlowArrow
import io.github.krosstack.kscope.diagram.flow.FlowStepKind
import io.github.krosstack.kscope.diagram.flow.walk.StepPosition
import io.github.krosstack.kscope.diagram.flow.walk.WalkArrow
import io.github.krosstack.kscope.diagram.flow.walk.WalkBox
import io.github.krosstack.kscope.diagram.flow.walk.WalkGraph
import io.github.krosstack.kscope.diagram.flow.walk.coverage.StepCoverage

internal class StateMerge(main: WalkGraph) {
    private val coverage = StepCoverage().apply { observe(main, main.boxes.map { it.box.key }.toSet()) }
    private val known = main.boxes.associateBy { it.declaration.id }.toMutableMap()
    private val mainKeys = main.boxes.map { it.box.key }.toSet()
    private val facts = main.boxes.associate { it.box.key to StateBoxFacts(it.box) }.toMutableMap()
    private val existing = main.arrows.map { it.arrow }.toMutableSet()
    private val added = mutableListOf<WalkBox>()
    private val arrows = mutableListOf<WalkArrow>()

    val boxes: List<WalkBox> get() = added.toList()

    val edges: List<WalkArrow> get() = arrows.toList()

    fun add(candidate: StateCandidate, graph: WalkGraph, keep: Set<String>) {
        coverage.observe(graph, keep)
        val remap = graph.boxes.filter { it.box.key in keep }.associate { node ->
            node.box.key to mergeBox(node)
        }
        graph.arrows.filter { it.arrow.from in keep && it.arrow.to in keep }.forEach { edge ->
            addArrow(
                edge.copy(
                    arrow = edge.arrow.copy(
                        from = remap.getValue(edge.arrow.from),
                        to = remap.getValue(edge.arrow.to),
                    ),
                ),
            )
        }
        addRead(candidate)
    }

    fun addRead(candidate: StateCandidate) {
        val target = known.getValue(candidate.property).box.key
        addArrow(
            WalkArrow(
                FlowArrow(candidate.starter, target, FlowStepKind.READS),
                StepPosition.at(null, FlowStepKind.READS, target),
            ),
        )
        refreshFacts()
    }

    private fun mergeBox(node: WalkBox): String {
        val kept = known[node.declaration.id] ?: addBox(node)
        kept.sourceDeclarations = kept.sourceDeclarations + node.sourceDeclarations
        kept.box = facts.getValue(kept.box.key).merge(kept.box, node.box, coverage.moreCalls(node.declaration.id))
        if (kept.box.key !in mainKeys) kept.box = kept.box.copy(depth = minOf(kept.box.depth, node.box.depth))
        kept.outsidePosition = listOfNotNull(kept.outsidePosition, node.outsidePosition).minOrNull()
        return kept.box.key
    }

    private fun addBox(node: WalkBox): WalkBox {
        val box = node.box.copy(key = "b${known.size}", isSelected = false)
        val kept = WalkBox(node.declaration, node.band, box, node.sourceDeclarations)
        known[node.declaration.id] = kept
        facts[box.key] = StateBoxFacts(box)
        added += kept
        return kept
    }

    private fun refreshFacts() {
        val incoming = existing.groupBy { it.to }
        known.values.forEach { node ->
            val steps = incoming[node.box.key].orEmpty()
            node.box = node.box.copy(
                isPassedOn = !node.box.isSelected && steps.isNotEmpty() && steps.all { it.how == FlowStepKind.PASSES },
                moreCalls = coverage.moreCalls(node.declaration.id),
            )
        }
    }

    private fun addArrow(edge: WalkArrow) {
        if (existing.add(edge.arrow)) arrows += edge
    }
}
