package io.github.krosstack.kscope.diagram.flow.walk.state

import io.github.krosstack.kscope.diagram.flow.walk.WalkBox
import io.github.krosstack.kscope.diagram.flow.walk.WalkGraph
import io.github.krosstack.kscope.diagram.flow.walk.flowHome
import io.github.krosstack.kscope.model.NodeRef

internal class StatePaths(private val graph: WalkGraph) {
    fun keep(through: Set<NodeRef>): Set<String> {
        val targets = graph.boxes.filter { it.box.key != graph.root && home(it) in through }.map { it.box.key }
        val arrows = graph.arrows.map { it.arrow }
        return reachable(targets, arrows.groupBy({ it.to }, { it.from })) +
            reachable(targets, arrows.groupBy({ it.from }, { it.to }))
    }

    private fun reachable(starts: List<String>, outgoing: Map<String, List<String>>): Set<String> {
        val seen = starts.toMutableSet()
        val pending = ArrayDeque(starts)
        while (pending.isNotEmpty()) {
            outgoing[pending.removeFirst()].orEmpty().filter { seen.add(it) }.forEach { pending.addLast(it) }
        }
        return seen
    }

    companion object {
        fun home(box: WalkBox): NodeRef = flowHome(box.declaration)
    }
}
