package io.github.krosstack.kscope.diagram.flow.walk.starter

import io.github.krosstack.kscope.diagram.flow.FlowRequest
import io.github.krosstack.kscope.diagram.flow.FlowStepKind
import io.github.krosstack.kscope.diagram.flow.walk.FlowWorld
import io.github.krosstack.kscope.model.RelationKind
import io.github.krosstack.kscope.model.SymbolCategory
import io.github.krosstack.kscope.model.SymbolId
import io.github.krosstack.kscope.model.SymbolKind
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

internal class StarterEligibilityTest {
    @Test
    fun `constructors and initializers draw their owning type once without consuming extra slots`() {
        val world = FlowWorld()
        val root = world.function("root")
        val owner = world.type("Screen")
        val kinds = listOf("kotlin.constructor", "java.constructor", "kotlin.initializer", "java.initializer")
        kinds.forEachIndexed { index, kind ->
            val caller = world.function("initialize$index", owner)
            changeKind(world, caller, kind)
            world.step(caller, root, RelationKind.REFERENCES, "callable-reference")
        }
        val ordinary = world.function("zCaller")
        world.call(ordinary, root)
        val flows = (0..2).map { world.flow(root, it, FlowRequest(root.value, starters = 2)) }
        assertEquals(1, flows.distinct().size)
        val flow = flows.first()
        assertEquals(listOf(owner.value, ordinary.value), flow.boxes.filter { it.isStarter }.map { it.symbol })
        assertEquals(FlowStepKind.PASSES, flow.arrows.first().how)
        assertEquals(0, flow.counts.moreStarters)
    }

    @Test
    fun `unsupported callers without an owning type are counted and leave room for supported callers`() {
        val world = FlowWorld()
        val root = world.function("root")
        for (kind in listOf("kotlin.constructor", "java.initializer", "kotlin.parameter")) {
            val caller = world.function("a$kind")
            changeKind(world, caller, kind)
            world.call(caller, root)
        }
        val caller = world.function("zCaller")
        world.call(caller, root)
        val flow = world.flow(root, request = FlowRequest(root.value, starters = 1))
        assertEquals(caller.value, flow.boxes.single { it.isStarter }.symbol)
        assertEquals(3, flow.counts.moreStarters)
    }

    @Test
    fun `unsupported forward targets are skipped before the cap and the type aggregation`() {
        val world = FlowWorld()
        val owner = world.type("Model")
        val root = world.function("root", owner)
        val target = world.function("parameter")
        changeKind(world, target, "kotlin.parameter")
        world.call(root, target)
        for (selected in listOf(root, owner)) {
            val flow = world.flow(selected)
            assertEquals(1, flow.boxes.size)
            assertTrue(flow.arrows.isEmpty())
            assertEquals(0, flow.boxes.single().moreCalls)
        }
    }

    @Test
    fun `constructor starters use recorded owners even when their identities cannot be parsed`() {
        val world = FlowWorld()
        val root = world.function("root")
        val owner = world.type("Screen")
        val constructor = world.function("initialize", owner)
        changeKind(world, constructor, "kotlin.constructor")
        val opaque = SymbolId("opaque type")
        world.world.symbols[opaque] = world.world.symbols.getValue(owner).copy(id = opaque)
        val symbol = world.world.symbols.getValue(constructor)
        world.world.symbols[constructor] = symbol.copy(container = opaque)
        world.call(constructor, root)
        assertEquals(opaque.value, world.flow(root).boxes.single { it.isStarter }.symbol)
    }

    private fun changeKind(world: FlowWorld, id: SymbolId, kind: String) {
        val symbol = world.world.symbols.getValue(id)
        val category = if (kind.endsWith("parameter")) SymbolCategory.VARIABLE else SymbolCategory.CALLABLE
        world.world.symbols[id] = symbol.copy(kind = SymbolKind(kind, category))
    }
}
