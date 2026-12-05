package io.github.krosstack.kscope.diagram.flow.walk.type

import io.github.krosstack.kscope.diagram.flow.FlowRequest
import io.github.krosstack.kscope.diagram.flow.walk.FlowGraph
import io.github.krosstack.kscope.diagram.flow.walk.FlowPlaces
import io.github.krosstack.kscope.diagram.flow.walk.FlowReader
import io.github.krosstack.kscope.diagram.flow.walk.FlowWorld
import io.github.krosstack.kscope.diagram.flow.walk.StepReader
import io.github.krosstack.kscope.diagram.flow.walk.WalkGraph
import io.github.krosstack.kscope.model.SymbolId
import io.github.krosstack.kscope.model.SymbolKind
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals

internal class TypeSourceDeclarationsTest {
    @Test
    fun `type boxes retain every represented member declaration`() {
        val world = FlowWorld()
        val owner = world.type("Model")
        val first = world.function("first", owner)
        val second = world.function("second", owner)
        val store = world.type("Store")
        val write = world.function("write", store)
        val read = world.function("read", store)
        world.call(first, write)
        world.call(second, read)
        val graph = walk(world, owner)
        assertEquals(setOf(first, second), graph.boxes.single { it.box.isSelected }.sourceDeclarations)
        assertEquals(setOf(write, read), graph.boxes.single { it.box.symbol == store.value }.sourceDeclarations)
    }

    @Test
    fun `type starter groups retain the constructors behind their displayed owner`() {
        val world = FlowWorld()
        val owner = world.type("Model")
        val member = world.function("save", owner)
        val screen = world.type("Screen")
        val constructors = listOf("first", "second").map { world.function(it, screen) }
        constructors.forEach { id ->
            val symbol = world.world.symbols.getValue(id)
            world.world.symbols[id] = symbol.copy(kind = SymbolKind("kotlin.constructor", symbol.kind.category))
            world.call(id, member)
        }
        val graph = walk(world, owner)
        assertEquals(constructors.toSet(), graph.boxes.single { it.box.isStarter }.sourceDeclarations)
    }

    private fun walk(world: FlowWorld, owner: SymbolId): WalkGraph {
        val reader = FlowReader(FlowGraph(world.world))
        val places = FlowPlaces(reader)
        return TypeWalk(reader, places, StepReader(reader, places)).walk(
            world.world.symbols.getValue(owner),
            FlowRequest(owner.value),
        )
    }
}
