package io.github.krosstack.kscope.diagram.dependency

import io.github.krosstack.kscope.diagram.fixture.SymbolGraph
import io.github.krosstack.kscope.diagram.fixture.SymbolWorld
import io.github.krosstack.kscope.model.RelationKind
import io.github.krosstack.kscope.spi.graph.RelationshipQuery
import io.github.krosstack.kscope.spi.graph.SymbolQuery
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

internal class DependencyReadingTest {
    private val allowed = RelationshipQuery(kinds = setOf(RelationKind.DEPENDS_ON), limit = Int.MAX_VALUE)

    @Test
    fun `dependency answers reuse one kind index read`() {
        val fixture = DependencyWorld()
        fixture.declare(configuration = "testImplementation")
        val graph = SymbolGraph(fixture.world)
        val dependencies = ModuleDependencies(graph)
        repeat(3) {
            assertEquals(ModuleDependencyKind.TEST, dependencies.kind(fixture.app, fixture.support))
            assertEquals(setOf(fixture.support), dependencies.testSupportModules)
        }
        assertEquals(listOf("relationships:depends-on"), graph.log)
    }

    @Test
    fun `the fixture rejects a second dependency kind read`() {
        val graph = SymbolGraph(SymbolWorld())
        graph.relationships(allowed)
        assertFailsWith<IllegalStateException> { graph.relationships(allowed) }
    }

    @Test
    fun `unfiltered mixed and other whole graph reads remain forbidden`() {
        val queries = listOf(
            RelationshipQuery(limit = Int.MAX_VALUE),
            RelationshipQuery(kinds = setOf(RelationKind.CALLS), limit = Int.MAX_VALUE),
            RelationshipQuery(kinds = setOf(RelationKind.CALLS, RelationKind.DEPENDS_ON), limit = Int.MAX_VALUE),
            RelationshipQuery(kinds = setOf(RelationKind.DEPENDS_ON)),
        )
        for (query in queries) {
            assertFailsWith<IllegalStateException> { SymbolGraph(SymbolWorld()).relationships(query) }
        }
        val graph = SymbolGraph(SymbolWorld())
        assertFailsWith<IllegalStateException> { graph.symbols(SymbolQuery(limit = Int.MAX_VALUE)) }
    }
}
