package io.github.krosstack.kscope.diagram.flow.walk.type

import io.github.krosstack.kscope.diagram.flow.FlowRequest
import io.github.krosstack.kscope.diagram.flow.FlowResult
import io.github.krosstack.kscope.diagram.flow.FlowStepKind
import io.github.krosstack.kscope.diagram.flow.walk.FlowBuilder
import io.github.krosstack.kscope.diagram.flow.walk.FlowGraph
import io.github.krosstack.kscope.diagram.flow.walk.FlowWorld
import io.github.krosstack.kscope.model.RelationKind
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

internal class TypeAggregationTest {
    @Test
    fun `a call into a group takes precedence over an earlier terminal query`() {
        val world = FlowWorld()
        val root = world.type("Model")
        val entity = world.type("Record")
        val symbol = world.world.symbols.getValue(entity)
        world.world.symbols[entity] = symbol.copy(attributes = mapOf("annotations" to "androidx.room.Entity"))
        val query = world.function("a", root, line = 1)
        world.step(query, entity, RelationKind.BINDS, "query-table")
        val execute = world.function("execute", entity)
        world.call(world.function("b", root, line = 2), execute)
        val tail = world.type("Tail")
        world.call(execute, world.function("tail", tail))
        for (mix in 0..2) {
            val flow = world.flow(root, mix)
            val database = flow.boxes.single { it.symbol == entity.value }
            val end = flow.boxes.single { it.symbol == tail.value }
            assertEquals(FlowStepKind.CALLS, flow.arrows.single { it.from == flow.root }.how)
            assertTrue(flow.order.any { it.from == database.key && it.to == end.key })
        }
    }

    @Test
    fun `a later member walk draws the call an earlier member walk omitted`() {
        val world = FlowWorld()
        val root = world.type("Model")
        val write = world.function("write", world.type("Store"))
        val tail = world.function("tail", world.type("Tail"))
        var previous = world.function("a", root, line = 1)
        repeat(12) { index ->
            val next = world.function("hop$index", world.type("Hop$index"))
            world.call(previous, next)
            previous = next
        }
        world.call(previous, write)
        world.call(write, tail)
        world.call(world.function("b", root, line = 2), write)
        for (mix in 0..2) {
            val flow = world.flow(root, mix)
            val store = flow.boxes.single { it.name == "Store" }
            val end = flow.boxes.single { it.name == "Tail" }
            assertTrue(flow.arrows.any { it.from == store.key && it.to == end.key })
            assertEquals(0, store.moreCalls)
        }
    }

    @Test
    fun `large types resolve only the members that will be walked`() {
        val world = FlowWorld()
        val root = world.type("Large")
        repeat(2_000) { world.function("member$it", root, line = it + 1) }
        val graph = FlowGraph(world.world)
        val flow = (FlowBuilder(graph).build(FlowRequest(root.value)) as FlowResult.Built).flow
        assertEquals(2_000, flow.counts.members)
        assertEquals(14, flow.counts.membersWalked)
        assertFalse(flow.counts.isCutByReadLimit)
        assertTrue(graph.log.size < 60)
    }

    @Test
    fun `entry only observations do not mask a downstream passed callback`() {
        val world = TypeAggregationWorld()
        val request = world.passedStarter()
        val flow = world.fixture.flow(world.root, request = request)
        val store = flow.boxes.single { it.symbol == world.store.value }
        assertTrue(store.isPassedOn)
        assertFalse(store.isStarter)
        assertEquals(1, store.depth)
        assertTrue(flow.boxes.none { it.name == "hidden.kt" })
    }

    @Test
    fun `a group reached downstream keeps its distance beside an entry only starter`() {
        val world = TypeAggregationWorld()
        val request = world.downstreamStarter()
        val flow = world.fixture.flow(world.root, request = request)
        val store = flow.boxes.single { it.symbol == world.store.value }
        assertEquals(1, store.depth)
        assertFalse(store.isStarter)
        assertEquals(flow.root, flow.arrows.single().from)
        assertEquals(store.key, flow.arrows.single().to)
        assertEquals(store.key, flow.order.single().to)
    }

    @Test
    fun `overlapping member walks count each declaration once`() {
        val world = TypeAggregationWorld()
        val request = world.repeatedFacts()
        val flow = world.fixture.flow(world.root, request = request)
        val store = flow.boxes.single { it.symbol == world.store.value }
        assertEquals(1, store.moreCalls)
        assertEquals(1, store.testDoubles)
        assertEquals(1, store.outside.size)
        assertTrue(flow.boxes.none { it.name == "Tail" || it.name == "Fake" })
    }

    @Test
    fun `distinct declarations in a group retain separate omitted counts`() {
        val world = TypeAggregationWorld()
        val request = world.repeatedFacts()
        val other = world.fixture.function("erase", world.store)
        world.fixture.call(other, world.fixture.function("end"))
        val members = world.fixture.world.symbols.values.filter { it.container == world.root }
        members.forEach { world.fixture.call(it.id, other, 2) }
        val flow = world.fixture.flow(world.root, request = request)
        assertEquals(2, flow.boxes.single { it.symbol == world.store.value }.moreCalls)
    }

    @Test
    fun `two groups at the same depth that lead to each other keep one arrow`() {
        val fixture = FlowWorld()
        val root = fixture.type("Model")
        val left = fixture.type("Left")
        val right = fixture.type("Right")
        val entry = fixture.function("entry", root)
        val first = fixture.function("first", left)
        val second = fixture.function("second", right)
        fixture.call(entry, first, 1)
        fixture.call(entry, second, 2)
        fixture.call(first, fixture.function("other", right), 1)
        fixture.call(second, fixture.function("back", left), 1)
        val flow = fixture.flow(root)
        val pairs = flow.arrows.map { it.from to it.to }
        val left2 = flow.boxes.single { it.symbol == left.value }.key
        val right2 = flow.boxes.single { it.symbol == right.value }.key
        assertFalse(left2 to right2 in pairs && right2 to left2 in pairs)
    }
}
