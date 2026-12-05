package io.github.krosstack.kscope.diagram.flow.walk.type

import io.github.krosstack.kscope.diagram.flow.FlowRequest
import io.github.krosstack.kscope.diagram.flow.walk.FlowWorld
import io.github.krosstack.kscope.model.SymbolFlag
import io.github.krosstack.kscope.model.SymbolId
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals

internal class TypeStarterCountsTest {
    @Test
    fun `one member retains five production callers and one test caller with and without a type cap`() {
        val world = FlowWorld()
        val root = world.type("Model")
        addCallers(world, world.function("member", root))
        for (cap in listOf(26, 3, 1)) {
            val flows = (0..2).map { world.flow(root, it, FlowRequest(root.value, boxes = cap)) }
            val drawn = minOf(3, cap - 1)
            assertEquals(1, flows.distinct().size)
            assertEquals(drawn, flows.first().boxes.count { it.isStarter })
            assertEquals(1, flows.first().counts.testStarters)
            assertEquals(5 - drawn, flows.first().counts.moreStarters)
        }
    }

    @Test
    fun `a shared caller removed by the type cap is counted once across members`() {
        val world = FlowWorld()
        val root = world.type("Model")
        val first = world.function("first", root)
        val second = world.function("second", root)
        addCallers(world, first)
        addCallers(world, second)
        val flow = world.flow(root, request = FlowRequest(root.value, boxes = 3))
        assertEquals(2, flow.boxes.count { it.isStarter })
        assertEquals(1, flow.counts.testStarters)
        assertEquals(3, flow.counts.moreStarters)
    }

    @Test
    fun `an excess caller drawn downstream by another member is not counted`() {
        val world = FlowWorld()
        val root = world.type("Model")
        val first = world.function("first", root, line = 1)
        val second = world.function("second", root, line = 2)
        repeat(3) { world.call(world.function("aCaller$it"), first) }
        val shared = world.function("zShared")
        world.call(shared, first)
        world.call(second, shared)
        val flows = (0..2).map { world.flow(root, it) }
        assertEquals(1, flows.distinct().size)
        assertEquals(3, flows.first().boxes.count { it.isStarter })
        assertEquals(0, flows.first().counts.moreStarters)
    }

    @Test
    fun `type flows retain excess and test callers once across members`() {
        for (memberCount in 1..2) {
            val world = FlowWorld()
            val root = world.type("Model")
            val members = (1..memberCount).map { world.function("member$it", root) }
            val callers = (1..6).map { world.function("caller$it") }
            val test = callers.first()
            val symbol = world.world.symbols.getValue(test)
            world.world.symbols[test] = symbol.copy(flags = setOf(SymbolFlag.TEST))
            members.forEach { member -> callers.forEach { world.call(it, member) } }
            val flows = (0..2).map { world.flow(root, it) }
            assertEquals(1, flows.distinct().size)
            assertEquals(3, flows.first().boxes.count { it.isStarter })
            assertEquals(2, flows.first().counts.moreStarters)
            assertEquals(1, flows.first().counts.testStarters)
        }
    }

    @Test
    fun `a caller drawn by another member is not also counted as an excess starter`() {
        val world = FlowWorld()
        val root = world.type("Model")
        val first = world.function("first", root, line = 1)
        val second = world.function("second", root, line = 2)
        repeat(3) { world.call(world.function("aCaller$it"), first) }
        val shared = world.function("zShared")
        world.call(shared, first)
        world.call(shared, second)
        val flows = (0..2).map { world.flow(root, it) }
        assertEquals(1, flows.distinct().size)
        assertEquals(4, flows.first().boxes.count { it.isStarter })
        assertEquals(0, flows.first().counts.moreStarters)
    }

    private fun addCallers(world: FlowWorld, member: SymbolId) {
        val test = world.function("aTest")
        val symbol = world.world.symbols.getValue(test)
        world.world.symbols[test] = symbol.copy(flags = setOf(SymbolFlag.TEST))
        world.call(test, member)
        for (index in 1..5) {
            world.call(world.function("caller$index"), member)
        }
    }
}
