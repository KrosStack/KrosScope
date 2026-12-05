package io.github.krosstack.kscope.diagram.flow.walk

import io.github.krosstack.kscope.diagram.flow.FlowRequest
import io.github.krosstack.kscope.model.RelationKind
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

internal class StarterTraversalTest {
    @Test
    fun `starter entry precedes the downstream walk and its descendants are expanded once`() {
        val world = StarterFlowWorld()
        world.called()
        for (mix in 0..2) {
            val flow = world.fixture.flow(world.root, mix)
            val symbols = flow.boxes.associate { it.key to it.symbol }
            val pairs = flow.order.map { symbols[it.from] to symbols[checkNotNull(it.to)] }
            assertEquals(
                listOf(
                    world.caller.value to world.root.value,
                    world.root.value to world.middle.value,
                    world.middle.value to world.caller.value,
                    world.caller.value to world.tail.value,
                    world.tail.value to world.end.value,
                ),
                pairs,
            )
            assertEquals(listOf(0, 1, 2, 3, 4), flow.order.map { it.depth })
            assertTrue(flow.order.none { it.isRepeat })
        }
    }

    @Test
    fun `a starter reached only by passing is drawn without following its calls`() {
        val world = StarterFlowWorld()
        world.passed()
        for (mix in 0..2) {
            val flow = world.fixture.flow(world.root, mix)
            val caller = flow.boxes.single { it.symbol == world.caller.value }
            assertTrue(caller.isStarter)
            assertTrue(caller.isPassedOn)
            assertEquals(2, caller.depth)
            assertFalse(flow.boxes.any { it.symbol == world.tail.value })
            assertEquals(0, caller.moreCalls)
        }
    }

    @Test
    fun `a starter reached by both passing and calling is followed in either site order`() {
        for (callLine in 1..2) {
            val world = StarterFlowWorld()
            world.fixture.call(world.middle, world.caller, callLine)
            world.fixture.step(world.middle, world.caller, RelationKind.REFERENCES, "callable-reference", 3 - callLine)
            for (mix in 0..2) {
                val flow = world.fixture.flow(world.root, mix)
                val caller = flow.boxes.single { it.symbol == world.caller.value }
                assertFalse(caller.isPassedOn)
                assertEquals(2, caller.depth)
                assertTrue(flow.boxes.any { it.symbol == world.end.value })
            }
        }
    }

    @Test
    fun `an existing starter does not reset the downstream depth limit`() {
        val world = StarterFlowWorld()
        world.called()
        for (mix in 0..2) {
            val flow = world.fixture.flow(world.root, mix, world.limited())
            val caller = flow.boxes.single { it.symbol == world.caller.value }
            assertEquals(2, caller.depth)
            assertEquals(1, caller.moreCalls)
            assertFalse(flow.boxes.any { it.symbol == world.tail.value })
            assertEquals(0, flow.boxes.single { it.symbol == world.middle.value }.moreCalls)
        }
    }

    @Test
    fun `a called starter remains above its tail in the shared module band`() {
        val world = StarterFlowWorld()
        world.called()
        val flow = world.fixture.flow(world.root)
        val caller = flow.boxes.single { it.symbol == world.caller.value }
        val tail = flow.boxes.single { it.symbol == world.tail.value }
        assertEquals(0, caller.band)
        assertEquals(2, caller.row)
        assertEquals(3, tail.row)
        assertEquals(caller.band, tail.band)
        assertTrue(caller.isStarter)
        assertEquals(2, caller.depth)
        assertEquals(3, tail.depth)
        assertFalse(caller.isPassedOn)
    }

    @Test
    fun `a reached starter can link existing boxes after the cap without adding new boxes`() {
        val world = StarterFlowWorld()
        world.called()
        world.fixture.call(world.root, world.end, 2)
        world.fixture.call(world.caller, world.end, 3)
        val request = FlowRequest(world.root.value, boxes = 4)
        val flow = world.fixture.flow(world.root, request = request)
        val caller = flow.boxes.single { it.symbol == world.caller.value }
        assertEquals(4, flow.boxes.size)
        assertEquals(1, caller.moreCalls)
        assertEquals(5, flow.arrows.size)
        val end = flow.boxes.single { it.symbol == world.end.value }
        assertTrue(flow.arrows.any { it.from == caller.key && it.to == end.key })
    }

    @Test
    fun `an entry only starter is unexpanded at depth minus one`() {
        val world = StarterFlowWorld()
        val flow = world.fixture.flow(world.root)
        val caller = flow.boxes.single { it.symbol == world.caller.value }
        assertTrue(caller.isStarter)
        assertEquals(-1, caller.depth)
        assertFalse(caller.isPassedOn)
        assertFalse(flow.boxes.any { it.symbol == world.tail.value })
    }
}
