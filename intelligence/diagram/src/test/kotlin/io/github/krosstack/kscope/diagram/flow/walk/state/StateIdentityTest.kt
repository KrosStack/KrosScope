package io.github.krosstack.kscope.diagram.flow.walk.state

import io.github.krosstack.kscope.diagram.flow.walk.FlowWorld
import io.github.krosstack.kscope.model.RepoPath
import io.github.krosstack.kscope.model.SymbolId
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

internal class StateIdentityTest {
    @Test
    fun `state property walks propagate distances after a shorter route activates`() {
        val world = StateWorld()
        val property = world.property("state", 1)
        val nodes = world.fixture.depthShortcut(property)
        val end = nodes.getValue("e")
        val owner = world.fixture.world.symbols.getValue(end).container
        world.fixture.call(world.root, world.fixture.function("effect", owner), 2)
        val flow = world.fixture.flow(world.root, request = world.request)
        assertEquals(1, flow.counts.stateProperties)
        assertEquals(3, assertNotNull(flow.state).boxes.single { it.symbol == end.value }.depth)
    }

    @Test
    fun `a starter reached downstream contributes its owning type to state qualification`() {
        val world = StateWorld()
        val property = world.property("state", 1)
        world.fixture.call(world.root, world.starter)
        world.fixture.call(property, world.fixture.function("observe", world.screen))
        val flow = world.fixture.flow(world.root, request = world.request)
        assertEquals(1, flow.counts.stateProperties)
        assertTrue(assertNotNull(flow.state).boxes.any { it.symbol == property.value })
    }

    @Test
    fun `a starter that is never reached downstream does not qualify state`() {
        val world = StateWorld()
        val property = world.property("state", 1)
        world.fixture.call(property, world.fixture.function("observe", world.screen))
        val flow = world.fixture.flow(world.root, request = world.request)
        assertEquals(0, flow.counts.stateProperties)
        assertTrue(assertNotNull(flow.state).boxes.isEmpty())
    }

    @Test
    fun `unrelated types with the same simple name in one module do not qualify state`() {
        val world = StateWorld()
        val first = world.fixture.qualifiedType("a", "Store", "storage")
        val second = world.fixture.qualifiedType("b", "Store", "storage")
        val property = world.property("unrelated", 1)
        world.fixture.call(world.root, world.fixture.function("write", first), 2)
        world.fixture.call(property, world.fixture.function("read", second))
        for (mix in 0..2) {
            val flow = world.fixture.flow(world.root, mix, world.request)
            assertEquals(0, flow.counts.stateProperties)
            assertTrue(assertNotNull(flow.state).boxes.isEmpty())
        }
    }

    @Test
    fun `top level functions in different files with the same basename do not qualify state`() {
        val world = StateWorld()
        val write = world.fixture.function("topWrite")
        val read = world.fixture.function("topRead")
        val property = world.property("unrelated", 1)
        moveToFile(world.fixture, write, "src/main/a/Store.kt")
        moveToFile(world.fixture, read, "src/main/b/Store.kt")
        world.fixture.call(world.root, write, 2)
        world.fixture.call(property, read)
        val flow = world.fixture.flow(world.root, request = world.request)
        assertEquals(0, flow.counts.stateProperties)
        assertTrue(assertNotNull(flow.state).boxes.isEmpty())
    }

    private fun moveToFile(world: FlowWorld, id: SymbolId, path: String) {
        val symbol = world.world.symbols.getValue(id)
        val location = checkNotNull(symbol.declaration)
        world.world.symbols[id] = symbol.copy(
            declaration = location.copy(artifact = location.artifact.copy(path = RepoPath(path))),
        )
    }
}
