package io.github.krosstack.kscope.diagram.flow.walk

import io.github.krosstack.kscope.model.RelationKind
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

internal class FlowOrderTest {
    @Test
    fun `passing a callback waits for the first call before expanding its body`() {
        val world = FlowWorld()
        val root = world.function("root")
        val callback = world.function("callback")
        val runner = world.function("runner")
        val tail = world.function("tail")
        world.step(root, callback, RelationKind.REFERENCES, "callable-reference")
        world.call(root, runner, 2)
        world.call(runner, callback)
        world.call(callback, tail)
        for (mix in 0..2) {
            val flow = world.flow(root, mix)
            val symbols = flow.boxes.associate { it.key to it.symbol }
            val expected = listOf(callback, runner, callback, tail).map { it.value }
            assertEquals(expected, flow.order.map { symbols[it.to] })
            assertEquals(listOf(1, 1, 2, 3), flow.order.map { it.depth })
            assertFalse(flow.order[2].isRepeat)
        }
    }

    @Test
    fun `the sequence expands a call before moving to the next call of its parent`() {
        val world = FlowWorld()
        val root = world.function("start")
        val left = world.function("left")
        val right = world.function("right")
        val end = world.function("end")
        world.call(root, left)
        world.call(root, right, 2)
        world.call(left, end)
        world.call(right, end)
        val flow = world.flow(root)
        assertEquals(listOf("b1", "b3", "b2", "b3"), flow.order.map { it.to })
        assertEquals(listOf(1, 2, 1, 2), flow.order.map { it.depth })
        assertTrue(flow.order.last().isRepeat)
    }

    @Test
    fun `starters come first at depth zero and the selected declaration follows at depth one`() {
        val world = FlowWorld()
        val root = world.function("start")
        val starter = world.function("caller")
        val end = world.function("end")
        world.call(starter, root)
        world.call(root, end)
        val flow = world.flow(root)
        val starterKey = flow.boxes.single { it.isStarter }.key
        assertEquals(starterKey, flow.order.first().from)
        assertEquals(flow.root, flow.order.first().to)
        assertEquals(0, flow.order.first().depth)
        assertEquals(1, flow.order[1].depth)
        assertEquals(flow.root, flow.order[1].from)
    }
}
