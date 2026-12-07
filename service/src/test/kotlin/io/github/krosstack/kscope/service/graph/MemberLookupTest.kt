package io.github.krosstack.kscope.service.graph

import io.github.krosstack.kscope.service.lookup.MemberWorkspace
import io.github.krosstack.kscope.service.lookup.NodeResolver
import io.github.krosstack.kscope.spi.graph.GraphReader
import io.github.krosstack.kscope.spi.graph.SymbolQuery
import kotlin.test.Test
import kotlin.test.assertEquals

class MemberLookupTest {
    @Test
    fun `the fallback reads members by simple name without reading the graph`() {
        MemberWorkspace.within { scope ->
            val queries = mutableListOf<SymbolQuery>()
            val graph = object : GraphReader by scope.graph() {
                override fun symbols(query: SymbolQuery) = scope.graph().symbols(query).also { queries += query }
            }
            val matches = PointLookups(graph).membersNamed("Outer.Inner.greet")

            assertEquals(listOf(SymbolQuery(name = "greet", limit = Int.MAX_VALUE)), queries)
            assertEquals(
                listOf("sample.tests.Outer.Inner.greet", "sample.tests.Outer.Inner.greet"),
                matches.map { it.qualifiedName },
            )
        }
    }

    @Test
    fun `undotted names do not perform a fallback lookup`() {
        MemberWorkspace.within { scope ->
            val graph = object : GraphReader by scope.graph() {
                override fun symbols(query: SymbolQuery): Nothing = error("unexpected lookup: $query")
            }
            val lookups = PointLookups(graph)
            assertEquals(emptyList(), lookups.membersNamed("greet"))
            assertEquals(emptyList(), lookups.membersNamed(".greet"))
            assertEquals(emptyList(), lookups.membersNamed("Greeter."))
        }
    }

    @Test
    fun `a successful name lookup keeps exactly its original indexed queries`() {
        MemberWorkspace.within { scope ->
            val queries = mutableListOf<SymbolQuery>()
            val graph = object : GraphReader by scope.graph() {
                override fun symbols(query: SymbolQuery) = scope.graph().symbols(query).also { queries += query }
            }
            val name = "sample.tests.Greeter.greet"
            val resolved = NodeResolver(scope, PointLookups(graph)).resolve(name)

            assertEquals(1, resolved.candidates.size)
            assertEquals(
                listOf(
                    SymbolQuery(qualifiedName = name, limit = Int.MAX_VALUE),
                    SymbolQuery(name = name, limit = Int.MAX_VALUE),
                ),
                queries,
            )
        }
    }

    @Test
    fun `a dotted location never performs the member fallback even when the file is absent`() {
        MemberWorkspace.within { scope ->
            val queries = mutableListOf<SymbolQuery>()
            val graph = object : GraphReader by scope.graph() {
                override fun symbols(query: SymbolQuery) = scope.graph().symbols(query).also { queries += query }
            }
            val query = "missing.with.dots/File.kt:4"
            assertEquals(listOf(query), NodeResolver(scope, PointLookups(graph)).resolve(query).candidates)
            assertEquals(
                listOf(
                    SymbolQuery(qualifiedName = query, limit = Int.MAX_VALUE),
                    SymbolQuery(name = query, limit = Int.MAX_VALUE),
                ),
                queries,
            )
        }
    }
}
