package io.github.krosstack.kscope.diagram.flow.walk.layout

import io.github.krosstack.kscope.diagram.flow.Flow
import io.github.krosstack.kscope.diagram.flow.walk.FlowWorld
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

internal class FlowArrowsDownTest {
    @Test
    fun `every arrow of every acyclic fixture leads from a band to the same or a lower band and down a row`() {
        val flows = AcyclicFlows.all()
        flows.forEach { assertArrowsGoDown(it) }
        assertTrue(flows.all { it.arrows.isNotEmpty() })
    }

    @Test
    fun `a cycle of three keeps all its arrows even though one must point up`() {
        val world = FlowWorld()
        val first = world.function("first")
        val second = world.function("second", module = "other")
        val third = world.function("third", module = "last")
        world.call(first, second)
        world.call(second, third)
        world.call(third, first)
        assertEquals(3, world.flow(first).arrows.size)
    }

    private fun assertArrowsGoDown(flow: Flow) {
        val boxes = (flow.boxes + flow.state?.boxes.orEmpty()).associateBy { it.key }
        val arrows = flow.arrows + flow.state?.arrows.orEmpty()
        arrows.forEach { arrow ->
            val from = boxes.getValue(arrow.from)
            val to = boxes.getValue(arrow.to)
            val goesDown = from.band < to.band || (from.band == to.band && from.row < to.row)
            assertTrue(goesDown, "$arrow leads from band ${from.band} row ${from.row} to ${to.band} row ${to.row}")
        }
    }
}
