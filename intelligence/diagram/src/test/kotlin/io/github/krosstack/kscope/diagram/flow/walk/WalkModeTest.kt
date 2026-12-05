package io.github.krosstack.kscope.diagram.flow.walk

import io.github.krosstack.kscope.diagram.flow.FlowRequest
import io.github.krosstack.kscope.model.RelationKind
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

internal class WalkModeTest {
    @Test
    fun `declaration and state property walks follow their named step sets and starter policy`() {
        val world = FlowWorld()
        val owner = world.type("Model")
        val other = world.type("Store")
        val property = world.world.property("state", owner)
        val read = world.world.property("value", other)
        val sibling = world.world.property("sibling", owner)
        val called = world.function("called")
        val caller = world.function("caller")
        world.call(caller, property)
        world.call(property, called)
        world.step(property, read, RelationKind.REFERENCES, "read", 2)
        world.step(property, sibling, RelationKind.REFERENCES, "read", 3)
        val reader = FlowReader(FlowGraph(world.world))
        val places = FlowPlaces(reader)
        val steps = StepReader(reader, places)
        val request = FlowRequest(property.value)
        val symbol = world.world.symbols.getValue(property)
        val declaration = DeclarationWalk(reader, steps, places, request).walk(symbol)
        val state = DeclarationWalk(reader, steps, places, request).walkState(symbol)
        assertEquals(setOf(property, called, caller), declaration.boxes.map { it.declaration.id }.toSet())
        assertEquals(1, declaration.starters.size)
        assertEquals(setOf(property, called, read), state.boxes.map { it.declaration.id }.toSet())
        assertTrue(state.starters.isEmpty())
    }
}
