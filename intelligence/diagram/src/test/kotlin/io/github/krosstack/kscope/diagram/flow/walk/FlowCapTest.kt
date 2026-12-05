package io.github.krosstack.kscope.diagram.flow.walk

import io.github.krosstack.kscope.diagram.flow.FlowRequest
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

internal class FlowCapTest {
    @Test
    fun `reopening a depth cut still respects the box cap`() {
        val world = FlowWorld()
        val root = world.function("root")
        val nodes = world.depthShortcut(root)
        val flow = world.flow(root, request = FlowRequest(root.value, depth = 3, boxes = 6))
        assertEquals(6, flow.boxes.size)
        assertTrue(flow.boxes.none { it.symbol == nodes.getValue("e").value })
        val cut = flow.boxes.single { it.symbol == nodes.getValue("d").value }
        assertEquals(2, cut.depth)
        assertEquals(1, cut.moreCalls)
    }

    @Test
    fun `the default cap includes the selected declaration and its starters`() {
        val world = FlowWorld()
        val root = world.function("start")
        var tail = root
        repeat(40) {
            val next = world.function("step$it")
            world.call(tail, next)
            tail = next
        }
        repeat(4) { world.call(world.function("caller$it"), root) }
        val flow = world.flow(root)
        assertEquals(26, flow.boxes.size)
        assertEquals(4, flow.boxes.count { it.isStarter })
        assertEquals(1, flow.boxes.sumOf { it.moreCalls })
        assertEquals(26, flow.counts.boxes)
    }

    @Test
    fun `selected steps respect the cap and every omitted call is counted`() {
        val world = FlowWorld()
        val root = world.function("start")
        repeat(30) {
            val child = world.function("child$it")
            world.call(root, child, it + 1)
            world.call(child, world.function("grandchild$it"))
        }
        val flow = world.flow(root)
        assertEquals(26, flow.boxes.size)
        assertEquals(30, flow.boxes.sumOf { it.moreCalls })
        assertEquals(5, flow.boxes.single { it.isSelected }.moreCalls)
        assertEquals(25, flow.arrows.size)
        assertTrue(flow.boxes.none { it.name.startsWith("grandchild") })
    }

    @Test
    fun `an edge to an existing box survives an exhausted box cap`() {
        val world = FlowWorld()
        val root = world.function("start")
        val left = world.function("left")
        val right = world.function("right")
        world.call(root, left)
        world.call(root, right, 2)
        world.call(left, right)
        val flow = world.flow(root, request = FlowRequest(root.value, boxes = 3))
        assertEquals(3, flow.arrows.size)
        assertEquals(0, flow.boxes.sumOf { it.moreCalls })
        assertTrue(flow.order.last().isRepeat)
    }

    @Test
    fun `depth one and two count only the steps beyond the chosen depth`() {
        val world = FlowWorld()
        val root = world.function("start")
        val first = world.function("first")
        val second = world.function("second")
        val third = world.function("third")
        world.call(root, first)
        world.call(first, second)
        world.call(second, third)
        for (depth in 1..2) {
            val flow = world.flow(root, request = FlowRequest(root.value, depth = depth))
            assertEquals(depth + 1, flow.boxes.size)
            assertEquals(1, flow.boxes.last().moreCalls)
        }
    }
}
