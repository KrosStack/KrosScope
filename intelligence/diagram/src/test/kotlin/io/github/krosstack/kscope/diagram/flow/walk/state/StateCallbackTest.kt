package io.github.krosstack.kscope.diagram.flow.walk.state

import io.github.krosstack.kscope.diagram.flow.FlowStepKind
import io.github.krosstack.kscope.model.RelationKind
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

internal class StateCallbackTest {
    @Test
    fun `state preserves calls and passes from the same property to one target`() {
        for (passLine in listOf(1, 3)) {
            val world = StateWorld()
            val property = world.property("state", 1)
            world.fixture.step(property, world.read, RelationKind.REFERENCES, "callable-reference", passLine)
            world.fixture.call(property, world.read, 2)
            val tail = world.fixture.function("tail")
            world.fixture.call(world.read, tail)
            for (mix in 0..2) {
                val flow = world.fixture.flow(world.root, mix, world.request)
                val state = assertNotNull(flow.state)
                val source = state.boxes.single { it.symbol == property.value }
                val target = state.boxes.single { it.symbol == world.read.value }
                val kinds = state.arrows.filter { it.from == source.key && it.to == target.key }.map { it.how }
                assertEquals(setOf(FlowStepKind.CALLS, FlowStepKind.PASSES), kinds.toSet())
                assertFalse(target.isPassedOn)
                assertTrue(state.boxes.any { it.symbol == tail.value })
            }
        }
    }

    @Test
    fun `a callback called by either property is followed after merging in either read order`() {
        for (firstRead in 1..2) {
            val world = StateWorld()
            val passed = world.property("passed", firstRead)
            val called = world.property("called", 3 - firstRead)
            val callback = world.read
            val tail = world.fixture.function("tail")
            world.fixture.step(passed, callback, RelationKind.REFERENCES, "callable-reference")
            world.fixture.call(called, callback)
            world.fixture.call(callback, tail)
            world.fixture.world.unresolvedCall(callback, 2)
            world.fixture.world.notAnalysedCall(callback, 3)
            for (mix in 0..2) {
                val flow = world.fixture.flow(world.root, mix, world.request)
                val state = assertNotNull(flow.state)
                val box = state.boxes.single { it.symbol == callback.value }
                assertEquals(2, flow.counts.stateProperties)
                assertFalse(box.isPassedOn)
                assertEquals(listOf("missing", "native"), box.outside)
                assertTrue(state.boxes.any { it.symbol == tail.value })
            }
        }
    }
}
