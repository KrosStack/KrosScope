package io.github.krosstack.kscope.diagram.flow.walk.state

import io.github.krosstack.kscope.diagram.flow.FlowRequest
import io.github.krosstack.kscope.diagram.flow.FlowResult
import io.github.krosstack.kscope.diagram.flow.FlowStepKind
import io.github.krosstack.kscope.diagram.flow.walk.FlowBuilder
import io.github.krosstack.kscope.diagram.flow.walk.FlowGraph
import io.github.krosstack.kscope.model.RelationKind
import io.github.krosstack.kscope.model.SymbolCategory
import io.github.krosstack.kscope.model.SymbolKind
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

internal class StateReturnTest {
    @Test
    fun `reads of variables that have no flow cannot become state boxes`() {
        val world = StateWorld()
        val parameter = world.property("parameter", 1)
        val symbol = world.fixture.world.symbols.getValue(parameter)
        world.fixture.world.symbols[parameter] = symbol.copy(
            kind = SymbolKind("kotlin.parameter", SymbolCategory.VARIABLE),
        )
        world.fixture.call(parameter, world.read)
        val flow = world.fixture.flow(world.root, request = world.request)
        assertEquals(0, flow.counts.stateProperties)
        assertTrue(assertNotNull(flow.state).boxes.isEmpty())
    }

    @Test
    fun `two of three read properties reach a class the selected flow goes through`() {
        val world = StateWorld()
        val first = world.property("first", 1)
        val second = world.property("second", 2)
        val unrelated = world.property("unrelated", 3)
        world.fixture.call(first, world.read)
        world.fixture.call(second, world.read)
        world.fixture.call(unrelated, world.fixture.function("elsewhere", world.fixture.type("Other")))
        val flow = world.fixture.flow(world.root, request = world.request)
        val state = assertNotNull(flow.state)
        assertEquals(2, flow.counts.stateProperties)
        assertEquals(0, flow.counts.stateNotDrawn)
        assertEquals(2, state.arrows.count { it.how == FlowStepKind.READS })
        assertFalse(state.boxes.any { it.symbol == unrelated.value })
        assertEquals(1, state.boxes.count { it.symbol == world.read.value })
        assertTrue(state.boxes.none { it.isSelected })
        assertEquals(flow.boxes.size + state.boxes.size, (flow.boxes + state.boxes).map { it.key }.distinct().size)
    }

    @Test
    fun `six qualifying properties are kept in read order and the rest are counted`() {
        val world = StateWorld()
        val properties = (1..8).map { world.property("state$it", it) }
        properties.forEach { world.fixture.call(it, world.read) }
        val flow = world.fixture.flow(world.root, request = world.request)
        assertEquals(6, flow.counts.stateProperties)
        assertEquals(2, flow.counts.stateNotDrawn)
        val shown = assertNotNull(flow.state).boxes.map { it.symbol }
        assertTrue(properties.take(6).all { it.value in shown })
        assertFalse(properties.drop(6).any { it.value in shown })
    }

    @Test
    fun `state retains ancestors and descendants of matching classes and counts pruned branches`() {
        val world = StateWorld()
        val property = world.property("state", 1)
        val unrelated = world.fixture.function("unrelated", world.fixture.type("Other"))
        val below = world.fixture.function("below", module = "io")
        world.fixture.call(property, world.read)
        world.fixture.call(property, unrelated, 2)
        world.fixture.call(world.read, below)
        val state = assertNotNull(world.fixture.flow(world.root, request = world.request).state)
        assertTrue(state.boxes.any { it.symbol == below.value })
        assertFalse(state.boxes.any { it.symbol == unrelated.value })
        assertEquals(1, state.boxes.single { it.symbol == property.value }.moreCalls)
    }

    @Test
    fun `only property reads of other types become state steps`() {
        val world = StateWorld()
        val property = world.property("state", 1)
        val otherType = world.fixture.world.property("stored", world.store)
        val sameType = world.fixture.world.property("sibling", world.screen)
        world.fixture.step(property, otherType, RelationKind.REFERENCES, "read")
        world.fixture.step(property, sameType, RelationKind.REFERENCES, "read", 2)
        val state = assertNotNull(world.fixture.flow(world.root, request = world.request).state)
        assertTrue(state.boxes.any { it.symbol == otherType.value })
        assertFalse(state.boxes.any { it.symbol == sameType.value })
        assertEquals(2, state.arrows.count { it.how == FlowStepKind.READS })
    }

    @Test
    fun `unsearched candidates are counted when the shared read budget ends`() {
        val world = StateWorld()
        repeat(8) { world.fixture.call(world.property("state$it", it + 1), world.read) }
        val flows = (15..35).map { limit ->
            val graph = FlowGraph(world.fixture.world)
            (FlowBuilder(graph, limit).build(world.request) as FlowResult.Built).flow
        }
        assertTrue(flows.any { it.counts.stateNotSearched > 0 })
        assertTrue(flows.filter { it.counts.stateNotSearched > 0 }.all { it.counts.isCutByReadLimit })
    }

    @Test
    fun `state is absent when it was not requested`() {
        val world = StateWorld()
        val flow = world.fixture.flow(world.root, request = FlowRequest(world.root.value))
        assertNull(flow.state)
    }

    @Test
    fun `state adds only declarations and arrows absent from the main flow`() {
        val world = StateWorld()
        val property = world.property("state", 1)
        world.fixture.call(property, world.write)
        val flow = world.fixture.flow(world.root, request = world.request)
        val state = assertNotNull(flow.state)
        assertEquals(listOf(property.value), state.boxes.map { it.symbol })
        assertTrue(state.arrows.none { it in flow.arrows })
        assertEquals(2, state.arrows.size)
    }

    @Test
    fun `each qualifying state property has a ten box walk`() {
        val world = StateWorld()
        val property = world.property("state", 1)
        world.fixture.call(property, world.read)
        var tail = world.read
        repeat(15) {
            val next = world.fixture.function("step$it")
            world.fixture.call(tail, next)
            tail = next
        }
        val flow = world.fixture.flow(world.root, request = world.request)
        val state = assertNotNull(flow.state)
        assertEquals(1, flow.counts.stateProperties)
        assertEquals(10, state.boxes.size)
        assertEquals(1, state.boxes.sumOf { it.moreCalls })
    }
}
