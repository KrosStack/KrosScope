package io.github.krosstack.kscope.diagram.flow.walk.order

import io.github.krosstack.kscope.diagram.flow.FlowOrderStep
import io.github.krosstack.kscope.diagram.flow.followsTarget
import io.github.krosstack.kscope.diagram.flow.walk.WalkGraph

internal class FlowOrder(private val graph: WalkGraph) {
    private val byKey = graph.boxes.associateBy { it.box.key }
    private val starters = graph.starters.ifEmpty { graph.boxes.filter { it.box.isStarter }.map { it.box.key } }
    private val entries = graph.arrows.filter { it.arrow.from in starters && it.arrow.to == graph.root }
    private val outgoing = (graph.arrows - entries.toSet()).groupBy { it.arrow.from }
    private val seen = mutableSetOf<String>()
    private val steps = mutableListOf<FlowOrderStep>()

    fun steps(): List<FlowOrderStep> {
        starters.forEach { starter ->
            entries.filter { it.arrow.from == starter }.forEach { edge ->
                steps += FlowOrderStep(
                    edge.arrow.from,
                    edge.arrow.to,
                    edge.arrow.how,
                    depth = 0,
                )
            }
        }
        visit(graph.root, depth = 1)
        return steps.toList()
    }

    private fun visit(key: String, depth: Int) {
        if (!seen.add(key)) return
        val box = byKey.getValue(key)
        val items = outgoing[key].orEmpty().map { OrderItem.Edge(it) } + listOfNotNull(
            box.outsidePosition?.takeIf { box.box.outside.isNotEmpty() }
                ?.let { OrderItem.Outside(it, box.box.outside) },
        )
        items.sortedWith(itemOrder).forEach { item ->
            when (item) {
                is OrderItem.Outside -> steps += FlowOrderStep(key, depth = depth, outside = item.names)
                is OrderItem.Edge -> follow(item, depth)
            }
        }
    }

    private fun follow(item: OrderItem.Edge, depth: Int) {
        val edge = item.edge.arrow
        val isRepeat = edge.how.followsTarget && edge.to in seen
        steps += FlowOrderStep(edge.from, edge.to, edge.how, depth, isRepeat = isRepeat)
        if (edge.how.followsTarget) visit(edge.to, depth + 1)
    }

    private companion object {
        val itemOrder: Comparator<OrderItem> = compareBy<OrderItem>(
            { it.position.phase },
            { it.position.line },
            { it.position.column },
            { it is OrderItem.Outside },
            { it.position.kind },
            { it.position.target },
        )
    }
}
