package io.github.krosstack.kscope.diagram.flow.walk.state

import io.github.krosstack.kscope.diagram.flow.FlowRequest
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

internal class StateCoverageTest {
    @Test
    fun `state coverage keeps only the call that every joined picture still omits`() {
        val world = StateWorld()
        val first = world.fixture.function("first")
        val second = world.fixture.function("second")
        world.fixture.call(world.write, first)
        world.fixture.call(world.write, second, 2)
        val property = world.property("state", 1)
        repeat(7) { index ->
            world.fixture.call(property, world.fixture.function("unrelated$index"), index + 1)
        }
        world.fixture.call(property, world.write, 8)
        val request = FlowRequest(world.root.value, boxes = 3, withState = true)
        for (mix in 0..2) {
            val flow = world.fixture.flow(world.root, mix, request)
            val state = requireNotNull(flow.state)
            assertTrue(state.boxes.any { it.symbol == first.value })
            assertTrue(state.boxes.none { it.symbol == second.value })
            assertEquals(1, flow.boxes.single { it.symbol == world.write.value }.moreCalls)
            assertEquals(7, state.boxes.single { it.symbol == property.value }.moreCalls)
        }
    }

    @Test
    fun `state arrows remove omissions from a capped main flow`() {
        val world = StateWorld()
        val tail = world.fixture.function("tail")
        world.fixture.call(world.write, tail)
        world.fixture.call(world.property("state", 1), world.write)
        val request = FlowRequest(world.root.value, boxes = 3, withState = true)
        val plain = world.fixture.flow(world.root, request = request.copy(withState = false))
        assertEquals(1, plain.boxes.single { it.symbol == world.write.value }.moreCalls)
        for (mix in 0..2) {
            val flow = world.fixture.flow(world.root, mix, request)
            val write = flow.boxes.single { it.symbol == world.write.value }
            val state = requireNotNull(flow.state)
            val end = state.boxes.single { it.symbol == tail.value }
            assertTrue(state.arrows.any { it.from == write.key && it.to == end.key })
            assertEquals(0, write.moreCalls)
        }
    }
}
