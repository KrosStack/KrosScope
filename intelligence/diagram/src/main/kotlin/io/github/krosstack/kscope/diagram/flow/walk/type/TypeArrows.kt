package io.github.krosstack.kscope.diagram.flow.walk.type

import io.github.krosstack.kscope.diagram.flow.FlowArrow
import io.github.krosstack.kscope.diagram.flow.precedence
import io.github.krosstack.kscope.diagram.flow.walk.WalkArrow
import io.github.krosstack.kscope.diagram.flow.walk.WalkBox

internal class TypeArrows {
    private val arrows = linkedMapOf<Pair<String, String>, WalkArrow>()

    fun add(edge: WalkArrow, groups: Map<String, String>) {
        val from = groups.getValue(edge.arrow.from)
        val to = groups.getValue(edge.arrow.to)
        val before = arrows[from to to]
        if (from != to && (before == null || edge.arrow.how.precedence < before.arrow.how.precedence)) {
            arrows[from to to] = edge.copy(arrow = FlowArrow(from, to, edge.arrow.how))
        }
    }

    fun kept(boxes: List<WalkBox>): List<WalkArrow> {
        val depths = boxes.associate { it.box.key to it.box.depth }
        val order = arrows.keys.withIndex().associate { it.value to it.index }
        return arrows.entries.filter { (pair, edge) ->
            val reverse = pair.second to pair.first
            val down = depths.getValue(edge.arrow.from) - depths.getValue(edge.arrow.to)
            reverse !in arrows || down < 0 || (down == 0 && order.getValue(pair) < order.getValue(reverse))
        }.map { it.value }
    }
}
