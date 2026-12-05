package io.github.krosstack.kscope.diagram.flow.walk

import io.github.krosstack.kscope.diagram.fixture.SymbolGraph
import io.github.krosstack.kscope.diagram.fixture.SymbolWorld
import io.github.krosstack.kscope.model.Symbol
import io.github.krosstack.kscope.spi.graph.GraphReader
import io.github.krosstack.kscope.spi.graph.SymbolQuery
import io.github.krosstack.kscope.spi.graph.WorkspaceStructure

internal class FlowGraph private constructor(
    private val world: SymbolWorld,
    private val graph: SymbolGraph,
    private val mix: Int,
) : GraphReader by graph {
    private val queries = mutableListOf<String>()
    val declarations = mutableListOf<Symbol>()

    val log: List<String> get() = graph.log + queries

    constructor(world: SymbolWorld, mix: Int = 0) : this(world, SymbolGraph(world, mix), mix)

    override fun structure(): WorkspaceStructure {
        queries += "structure"
        return graph.structure()
    }

    override fun symbols(query: SymbolQuery): List<Symbol> {
        graph.checkSymbolQuery(query)
        queries += "symbols:$query"
        val symbols = (world.symbols.values + declarations).filter { matches(it, query) }
            .sortedBy { it.id.value }.take(query.limit)
        return when (mix) {
            0 -> symbols

            1 -> symbols.reversed()

            else -> symbols.filterIndexed { index, _ -> index % 2 == 1 } +
                symbols.filterIndexed { index, _ -> index % 2 == 0 }
        }
    }

    fun count(prefix: String): Int = log.count { it.startsWith(prefix) }

    private fun matches(symbol: Symbol, query: SymbolQuery): Boolean =
        matchesName(symbol, query) && matchesPlace(symbol, query) && matchesKind(symbol, query)

    private fun matchesName(symbol: Symbol, query: SymbolQuery): Boolean =
        (query.name == null || symbol.name == query.name) &&
            (query.qualifiedName == null || symbol.qualifiedName == query.qualifiedName)

    private fun matchesPlace(symbol: Symbol, query: SymbolQuery): Boolean =
        (query.container == null || symbol.container == query.container) &&
            (query.artifact == null || symbol.declaration?.artifact == query.artifact)

    private fun matchesKind(symbol: Symbol, query: SymbolQuery): Boolean =
        (query.kindId == null || symbol.kind.id == query.kindId) &&
            (query.category == null || symbol.kind.category == query.category) &&
            (query.flag == null || query.flag in symbol.flags)
}
