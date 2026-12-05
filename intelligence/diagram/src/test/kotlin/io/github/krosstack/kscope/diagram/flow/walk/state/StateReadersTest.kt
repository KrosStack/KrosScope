package io.github.krosstack.kscope.diagram.flow.walk.state

import io.github.krosstack.kscope.diagram.flow.FlowStepKind
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

internal class StateReadersTest {
    @Test
    fun `every starter reading a shared property retains its reads arrow`() {
        val world = StateWorld()
        val property = world.sharedProperty()
        val flow = world.fixture.flow(world.root, request = world.request)
        val state = assertNotNull(flow.state)
        val target = state.boxes.single { it.symbol == property.value }
        val readers = flow.boxes.filter { it.isStarter }.map { it.key }.toSet()
        val arrows = state.arrows.filter { it.to == target.key && it.how == FlowStepKind.READS }
        assertEquals(readers, arrows.map { it.from }.toSet())
        assertEquals(2, arrows.size)
        assertEquals(1, flow.counts.stateProperties)
    }

    @Test
    fun `a repeated property after the state cap adds a reader without spending another slot`() {
        val world = StateWorld()
        val property = world.sharedProperty()
        repeat(6) { world.fixture.call(world.property("extra$it", it + 3), world.read) }
        val flow = world.fixture.flow(world.root, request = world.request)
        val state = assertNotNull(flow.state)
        val target = state.boxes.single { it.symbol == property.value }
        assertEquals(2, state.arrows.count { it.to == target.key && it.how == FlowStepKind.READS })
        assertEquals(6, flow.counts.stateProperties)
        assertEquals(1, flow.counts.stateNotDrawn)
    }
}
