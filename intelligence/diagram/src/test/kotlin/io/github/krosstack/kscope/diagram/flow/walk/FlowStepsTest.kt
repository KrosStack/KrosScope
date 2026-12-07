package io.github.krosstack.kscope.diagram.flow.walk

import io.github.krosstack.kscope.diagram.flow.FlowContractWorld
import io.github.krosstack.kscope.diagram.flow.FlowStepKind
import io.github.krosstack.kscope.model.ReasonCode
import io.github.krosstack.kscope.model.RelationKind
import io.github.krosstack.kscope.model.Resolution
import io.github.krosstack.kscope.model.SymbolId
import io.github.krosstack.kscope.model.SymbolKind
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

internal class FlowStepsTest {
    @Test
    fun `constructors and constructor sub kinds make no boxes`() {
        val world = FlowWorld()
        val root = world.function("start")
        val constructor = world.function("init")
        val type = world.type("Thing")
        val symbol = world.world.symbols.getValue(constructor)
        world.world.symbols[constructor] = symbol.copy(kind = SymbolKind("java.constructor", symbol.kind.category))
        world.call(root, constructor)
        world.step(root, type, RelationKind.CALLS, "constructor", 2)
        assertEquals(1, world.flow(root).boxes.size)
    }

    @Test
    fun `duplicate targets of one kind use their earliest line and column`() {
        val world = FlowWorld()
        val root = world.function("start")
        val first = world.function("first")
        val second = world.function("second")
        world.call(root, first, 10)
        world.call(root, second, 4, 8)
        world.call(root, first, 4, 2)
        val flow = world.flow(root)
        assertEquals(listOf("start", "first", "second"), flow.boxes.map { it.name })
        assertEquals(2, flow.arrows.size)
    }

    @Test
    fun `different step kinds to one target are preserved`() {
        val world = FlowWorld()
        val root = world.function("start")
        val target = world.function("target")
        world.call(root, target)
        world.step(root, target, RelationKind.REFERENCES, "callable-reference", 2)
        assertEquals(listOf(FlowStepKind.CALLS, FlowStepKind.PASSES), world.flow(root).arrows.map { it.how })
    }

    @Test
    fun `outside names are unique ordered by site and inserted at the first outside site`() {
        val world = FlowWorld()
        val root = world.function("start")
        val first = world.function("first")
        val last = world.function("last")
        world.call(root, first, 1)
        world.call(root, last, 8)
        outside(world, root, "later", 7)
        outside(world, root, "earlier", 3)
        outside(world, root, "earlier", 9)
        val flow = world.flow(root)
        assertEquals(listOf("earlier", "later"), flow.boxes.first().outside)
        assertEquals(listOf("b1", null, "b2"), flow.order.map { it.to })
        assertEquals(listOf("earlier", "later"), flow.order[1].outside)
    }

    @Test
    fun `a resolved row removes the unresolved twin at its exact site`() {
        val world = FlowWorld()
        val root = world.function("start")
        val target = world.function("target")
        world.call(root, target, 3, 5)
        world.world.relationships += world.world.relationships.last().copy(
            resolution = Resolution.Unresolved("target", ReasonCode("missing.classpath")),
        )
        val flow = world.flow(root)
        assertTrue(flow.boxes.first().outside.isEmpty())
        assertEquals(1, flow.arrows.size)
    }

    @Test
    fun `overloads receive parameter suffixes only when home and name collide`() {
        val world = FlowWorld()
        val root = world.function("start")
        val type = world.type("Service")
        val first = world.function("load", type, parameters = "kotlin.String")
        val second = world.function("load", type, parameters = "kotlin.Int")
        world.call(root, first)
        world.call(root, second, 2)
        assertEquals(listOf("(String)", "(Int)"), world.flow(root).boxes.drop(1).map { it.suffix })
    }

    @Test
    fun `unresolved calls at another column survive a resolved call on the same line`() {
        val world = FlowWorld()
        val root = world.function("start")
        world.call(root, world.function("target"), 3, 1)
        world.world.unresolvedCall(root, 3)
        assertEquals(listOf("missing"), world.flow(root).boxes.first().outside)
    }

    @Test
    fun `native and generated steps follow call sites in step kind and target order`() {
        val contracts = FlowContractWorld()
        val world = contracts.fixture
        val root = world.jniFunction("start")
        val generated = world.function("generated")
        val native = contracts.native
        val called = world.function("called")
        world.step(root, generated, RelationKind.GENERATES, line = 1)
        world.step(root, native, RelationKind.BINDS, line = 2)
        world.call(root, called, 10)
        val flow = world.flow(root)
        val expected = listOf(FlowStepKind.CALLS, FlowStepKind.NATIVE, FlowStepKind.GENERATES)
        assertEquals(expected, flow.arrows.map { it.how })
    }

    @Test
    fun `callbacks reached directly as both passes and calls are always followed`() {
        for (passLine in listOf(1, 3)) {
            val world = FlowWorld()
            val root = world.function("start")
            val callback = world.function("callback")
            world.step(root, callback, RelationKind.REFERENCES, "callable-reference", passLine)
            world.call(root, callback, 2)
            world.call(callback, world.function("end"))
            val flow = world.flow(root)
            assertEquals(3, flow.boxes.size)
            assertTrue(flow.boxes.none { it.isPassedOn })
        }
    }

    private fun outside(world: FlowWorld, root: SymbolId, name: String, line: Int) {
        world.world.unresolvedCall(root, line)
        val index = world.world.relationships.lastIndex
        val row = world.world.relationships[index]
        val resolution = Resolution.Unresolved(name, ReasonCode("other.reason"))
        world.world.relationships[index] = row.copy(resolution = resolution)
    }
}
