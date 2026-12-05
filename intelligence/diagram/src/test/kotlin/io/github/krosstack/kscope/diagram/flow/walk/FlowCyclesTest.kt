package io.github.krosstack.kscope.diagram.flow.walk

import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

internal class FlowCyclesTest {
    @Test
    fun `recursion ends at one box without a self arrow`() {
        val world = FlowWorld()
        val root = world.function("again")
        world.call(root, root)
        val flow = world.flow(root)
        assertEquals(1, flow.boxes.size)
        assertTrue(flow.arrows.isEmpty())
    }

    @Test
    fun `mutual calls keep only the first arrow`() {
        val world = FlowWorld()
        val root = world.function("first")
        val other = world.function("second")
        world.call(root, other)
        world.call(other, root)
        val flow = world.flow(root)
        assertEquals(2, flow.boxes.size)
        assertEquals(1, flow.arrows.size)
        assertEquals(flow.root, flow.arrows.single().from)
        assertTrue(flow.boxes.last().isStarter)
    }

    @Test
    fun `a cycle of three preserves its arrows and walks each step once`() {
        val world = FlowWorld()
        val root = world.function("first")
        val second = world.function("second")
        val third = world.function("third")
        world.call(root, second)
        world.call(second, third)
        world.call(third, root)
        val flow = world.flow(root)
        assertEquals(3, flow.boxes.size)
        assertEquals(3, flow.arrows.size)
        assertEquals(3, flow.order.size)
        assertTrue(flow.order.none { it.isRepeat })
    }
}
