package io.github.krosstack.kscope.diagram.flow.walk.order

import io.github.krosstack.kscope.diagram.flow.walk.StepPosition
import io.github.krosstack.kscope.diagram.flow.walk.WalkArrow

internal sealed interface OrderItem {
    val position: StepPosition

    data class Edge(val edge: WalkArrow) : OrderItem {
        override val position: StepPosition get() = edge.position
    }

    data class Outside(override val position: StepPosition, val names: List<String>) : OrderItem
}
