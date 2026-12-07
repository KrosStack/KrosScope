package io.github.krosstack.kscope.diagram.flow.walk.state

import io.github.krosstack.kscope.diagram.flow.FlowBox

internal class StateBoxFacts(first: FlowBox) {
    private val outsidePositions = first.outside.withIndex().associate { it.value to it.index }.toMutableMap()

    fun merge(before: FlowBox, observation: FlowBox, moreCalls: Int): FlowBox {
        observation.outside.forEachIndexed { index, name ->
            outsidePositions[name] = minOf(outsidePositions[name] ?: index, index)
        }
        return before.copy(
            outside = outsidePositions.keys.sortedWith(compareBy({ outsidePositions.getValue(it) }, { it })),
            moreCalls = moreCalls,
            testDoubles = maxOf(before.testDoubles, observation.testDoubles),
        )
    }
}
