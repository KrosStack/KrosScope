package io.github.krosstack.kscope.diagram.flow.role

import io.github.krosstack.kscope.diagram.fixture.SymbolGraph
import io.github.krosstack.kscope.diagram.fixture.SymbolWorld
import io.github.krosstack.kscope.diagram.fixture.facadeFunction
import io.github.krosstack.kscope.diagram.flow.name.declarationName
import io.github.krosstack.kscope.model.SymbolCategory
import io.github.krosstack.kscope.model.SymbolKind
import io.github.krosstack.kscope.model.Visibility
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

internal class RecordedRoleOwnerTest {
    @Test
    fun `a private top level function ignores an interface with its facade name`() {
        val world = SymbolWorld()
        world.type("FooKt", kind = "kotlin.interface")
        val id = world.facadeFunction("helper", "FooKt")
        val symbol = world.symbols.getValue(id).copy(visibility = Visibility.PRIVATE)
        val graph = SymbolGraph(world)
        assertEquals(Role.FUNCTION, RoleResolver(graph).resolve(symbol).role)
        assertNull(declarationName(symbol).owner)
        assertEquals(0, graph.count("symbol:"))
    }

    @Test
    fun `the recorded container wins over an unrelated interface in the descriptor`() {
        val world = SymbolWorld()
        val decoy = world.type("Contract", kind = "kotlin.interface")
        val owner = world.type("Owner")
        val id = world.function("run", decoy)
        val symbol = world.symbols.getValue(id).copy(container = owner)
        assertEquals(Role.FUNCTION, RoleResolver(SymbolGraph(world)).resolve(symbol).role)
        assertEquals("Owner", declarationName(symbol).owner)
    }

    @Test
    fun `members retain the role of their recorded interface view model or plain class`() {
        val world = SymbolWorld()
        val contract = world.type("Contract", kind = "kotlin.interface")
        val viewModel = world.type("Screen")
        world.symbols[viewModel] = world.symbols.getValue(viewModel).copy(
            attributes = mapOf("annotations" to "HiltViewModel"),
        )
        val plain = world.type("Plain")
        val resolver = RoleResolver(SymbolGraph(world))
        mapOf(contract to Role.INTERFACE, viewModel to Role.VIEW_MODEL, plain to Role.FUNCTION).forEach { (id, role) ->
            val member = world.symbols.getValue(world.function("run", id))
            assertEquals(role, resolver.resolve(member).role)
            assertEquals(world.symbols.getValue(id).name, declarationName(member).owner)
        }
    }

    @Test
    fun `files query files and schema versions cannot supply a function role`() {
        val world = SymbolWorld()
        val contract = world.type("Contract", kind = "kotlin.interface")
        val member = world.symbols.getValue(world.function("run", contract))
        val containers = listOf("kotlin.file", "sqldelight.query-file", "room.schema.version")
        val resolver = RoleResolver(SymbolGraph(world))
        containers.forEachIndexed { index, kind ->
            val id = world.type("Container$index", contract)
            world.symbols[id] = world.symbols.getValue(id).copy(
                kind = SymbolKind(kind, SymbolCategory.SCHEMA),
                attributes = mapOf("annotations" to "HiltViewModel"),
            )
            assertEquals(Role.FUNCTION, resolver.resolve(member.copy(container = id)).role)
        }
    }
}
