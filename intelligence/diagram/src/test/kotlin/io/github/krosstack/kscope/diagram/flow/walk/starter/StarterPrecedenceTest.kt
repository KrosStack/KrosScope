package io.github.krosstack.kscope.diagram.flow.walk.starter

import io.github.krosstack.kscope.diagram.flow.FlowStepKind
import io.github.krosstack.kscope.diagram.flow.walk.FlowWorld
import io.github.krosstack.kscope.model.RelationKind
import io.github.krosstack.kscope.model.SymbolId
import io.github.krosstack.kscope.model.SymbolKind
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals

internal class StarterPrecedenceTest {
    @Test
    fun `one caller keeps its earliest site and strongest kind in arrows and order`() {
        val world = FlowWorld()
        val model = world.type("Model")
        val root = world.function("selected", model)
        val screen = world.type("Screen")
        val first = world.function("first", screen)
        val second = world.function("second", screen)
        world.step(first, root, RelationKind.REFERENCES, "callable-reference", 1)
        world.call(second, root, 2)
        world.call(first, root, 3)
        val expected = world.flow(root)
        for (mix in 0..2) {
            val flow = world.flow(root, mix)
            val starters = flow.boxes.filter { it.isStarter }
            assertEquals(listOf(first.value, second.value), starters.map { it.symbol })
            assertEquals(listOf(FlowStepKind.CALLS, FlowStepKind.CALLS), flow.arrows.map { it.how })
            assertEquals(starters.map { it.key }, flow.order.map { it.from })
            assertEquals(listOf(FlowStepKind.CALLS, FlowStepKind.CALLS), flow.order.map { it.how })
            assertEquals(expected, flow)
            assertEquals(FlowStepKind.CALLS, world.flow(model, mix).arrows.single().how)
        }
    }

    @Test
    fun `one caller uses the strongest link across inherited selections`() {
        val world = FlowWorld()
        val root = world.function("selected", world.type("Model"))
        val contract = world.function("selected", world.type("Contract", kind = "kotlin.interface"))
        val caller = world.function("caller")
        world.step(root, contract, RelationKind.OVERRIDES)
        world.step(caller, root, RelationKind.REFERENCES, "callable-reference", 1)
        world.call(caller, contract, 2)
        for (mix in 0..2) {
            val flow = world.flow(root, mix)
            val starter = flow.boxes.single { it.isStarter }
            assertEquals(caller.value, starter.symbol)
            assertEquals(FlowStepKind.CALLS, flow.arrows.single { it.from == starter.key }.how)
            assertEquals(FlowStepKind.CALLS, flow.order.first().how)
        }
    }

    @Test
    fun `merged constructors and initializers prefer calls in either source order at both levels`() {
        val sources = listOf(
            listOf("kotlin.constructor", "kotlin.constructor"),
            listOf("kotlin.constructor", "kotlin.initializer"),
            listOf("java.initializer", "java.initializer"),
            listOf("java.initializer", "java.constructor"),
        )
        for (kinds in sources) {
            for (callLine in listOf(1, 3)) {
                val world = FlowWorld()
                val model = world.type("Model")
                val root = world.function("selected", model)
                val owner = world.type("Screen")
                val passed = source(world, owner, "passed", kinds.first())
                val called = source(world, owner, "called", kinds.last())
                world.step(passed, root, RelationKind.REFERENCES, "callable-reference", 2)
                world.call(called, root, callLine)
                for (selection in listOf(root, model)) {
                    assertFlows(world, selection, owner)
                }
            }
        }
    }

    private fun assertFlows(world: FlowWorld, selection: SymbolId, owner: SymbolId) {
        val expected = world.flow(selection)
        for (mix in 0..2) {
            val flow = world.flow(selection, mix)
            val starter = flow.boxes.single { it.isStarter }
            assertEquals(owner.value, starter.symbol)
            assertEquals(FlowStepKind.CALLS, flow.arrows.single { it.from == starter.key }.how)
            assertEquals(0, flow.counts.moreStarters)
            assertEquals(expected, flow)
        }
    }

    private fun source(world: FlowWorld, owner: SymbolId, name: String, kind: String): SymbolId {
        val id = world.function(name, owner)
        val symbol = world.world.symbols.getValue(id)
        world.world.symbols[id] = symbol.copy(kind = SymbolKind(kind, symbol.kind.category))
        return id
    }
}
