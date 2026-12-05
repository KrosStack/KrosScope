package io.github.krosstack.kscope.diagram.fixture

import io.github.krosstack.kscope.diagram.DiagramGraph
import io.github.krosstack.kscope.model.NodeRef
import io.github.krosstack.kscope.model.RelationKind
import io.github.krosstack.kscope.model.Relationship
import io.github.krosstack.kscope.model.Resolution
import io.github.krosstack.kscope.model.Symbol
import io.github.krosstack.kscope.model.SymbolId
import io.github.krosstack.kscope.spi.graph.GraphReader
import io.github.krosstack.kscope.spi.graph.RelationshipQuery
import io.github.krosstack.kscope.spi.graph.SymbolQuery
import io.github.krosstack.kscope.spi.graph.WorkspaceStructure

internal class SymbolGraph(private val world: SymbolWorld, private val mix: Int = 0) : GraphReader by DiagramGraph() {
    private val calls = mutableListOf<String>()

    val log: List<String> get() = calls

    fun count(prefix: String): Int = calls.count { it.startsWith(prefix) }

    override fun structure(): WorkspaceStructure = world.structure()

    override fun symbol(id: SymbolId): Symbol? {
        calls += "symbol:${id.value}"
        return world.symbols[id]
    }

    override fun symbols(query: SymbolQuery): List<Symbol> {
        calls += "symbols:${query.container?.value ?: query.qualifiedName ?: query.name}"
        checkSymbolQuery(query)
        return reorder(
            world.symbols.values.filter { symbol ->
                (query.name == null || symbol.name == query.name) &&
                    (query.qualifiedName == null || symbol.qualifiedName == query.qualifiedName) &&
                    (query.container == null || symbol.container == query.container)
            }.take(query.limit),
        )
    }

    override fun outgoing(node: NodeRef, kinds: Set<RelationKind>): List<Relationship> {
        calls += "outgoing:${(node as NodeRef.OfSymbol).id.value}"
        return reorder(world.relationships.filter { it.from == node && (kinds.isEmpty() || it.kind in kinds) })
    }

    override fun incoming(node: NodeRef, kinds: Set<RelationKind>): List<Relationship> {
        calls += "incoming:${(node as NodeRef.OfSymbol).id.value}"
        return reorder(
            world.relationships.filter {
                (it.resolution as? Resolution.Resolved)?.target == node && (kinds.isEmpty() || it.kind in kinds)
            },
        )
    }

    override fun relationships(query: RelationshipQuery): List<Relationship> {
        val allowed = RelationshipQuery(kinds = setOf(RelationKind.DEPENDS_ON), limit = Int.MAX_VALUE)
        if (query != allowed || count("relationships:depends-on") != 0) {
            calls += "forbidden:relationships"
            error("forbidden: relationships over the whole graph")
        }
        calls += "relationships:depends-on"
        return reorder(world.relationships.filter { it.kind == RelationKind.DEPENDS_ON })
    }

    fun checkSymbolQuery(query: SymbolQuery) {
        if (query.artifact == null && query.container == null && query.limit !in 1 until Int.MAX_VALUE) {
            calls += "forbidden:symbols"
            error("forbidden: symbols without an artifact, container or bounded limit")
        }
    }

    private fun <T> reorder(items: List<T>): List<T> = when (mix) {
        0 -> items
        1 -> items.reversed()
        else -> items.filterIndexed { index, _ -> index % 2 == 1 } + items.filterIndexed { index, _ -> index % 2 == 0 }
    }
}
