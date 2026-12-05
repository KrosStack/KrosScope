package io.github.krosstack.kscope.diagram.flow.walk

import io.github.krosstack.kscope.diagram.flow.FlowRequest
import io.github.krosstack.kscope.diagram.flow.FlowResult
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

internal class FlowReadLimitTest {
    @Test
    fun `the read limit stops expansion without claiming omitted calls`() {
        val world = FlowWorld()
        val root = world.function("start")
        val second = world.function("second")
        world.call(root, second)
        world.call(second, world.function("third"))
        val graph = FlowGraph(world.world)
        val flow = (FlowBuilder(graph, 6).build(FlowRequest(root.value)) as FlowResult.Built).flow
        assertTrue(flow.counts.isCutByReadLimit)
        assertTrue(graph.log.size <= 6)
        assertEquals(0, flow.boxes.last().moreCalls)
    }

    @Test
    fun `a chain uses at most three indexed reads per declaration plus constant setup`() {
        val world = FlowWorld()
        val root = world.function("start")
        var tail = root
        repeat(20) {
            val next = world.function("step$it")
            world.call(tail, next)
            tail = next
        }
        val graph = FlowGraph(world.world)
        val flow = (FlowBuilder(graph).build(FlowRequest(root.value)) as FlowResult.Built).flow
        assertFalse(flow.counts.isCutByReadLimit)
        assertEquals(21, flow.boxes.size)
        assertTrue(graph.log.size <= 3 * flow.boxes.size + 2)
        assertEquals(21, graph.count("outgoing:"))
        assertEquals(21, graph.count("incoming:"))
    }
}
