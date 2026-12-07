package io.github.krosstack.kscope.diagram.flow.walk

import io.github.krosstack.kscope.diagram.flow.flowKind
import io.github.krosstack.kscope.diagram.flow.read.BoundedReader
import io.github.krosstack.kscope.diagram.flow.read.READER_CALL_BUDGET
import io.github.krosstack.kscope.diagram.flow.read.ReadBudget
import io.github.krosstack.kscope.model.NodeRef
import io.github.krosstack.kscope.model.RelationKind
import io.github.krosstack.kscope.model.Relationship
import io.github.krosstack.kscope.model.Symbol
import io.github.krosstack.kscope.model.SymbolId
import io.github.krosstack.kscope.spi.graph.GraphReader
import io.github.krosstack.kscope.spi.graph.RelationshipQuery
import io.github.krosstack.kscope.spi.graph.SymbolQuery
import io.github.krosstack.kscope.spi.graph.WorkspaceStructure

internal class FlowReader(private val source: GraphReader, limit: Int = READER_CALL_BUDGET) : GraphReader by source {
    private val budget = ReadBudget(limit)
    private val bounded = BoundedReader(source, budget)
    private val leaving = mutableMapOf<SymbolId, List<Relationship>>()
    private val entering = mutableMapOf<SymbolId, List<Relationship>>()
    private val queries = mutableMapOf<SymbolQuery, List<Symbol>>()
    private val kinds = RelationKind.entries.toSet()
    private val workspace by lazy {
        if (budget.take()) {
            source.structure()
        } else {
            WorkspaceStructure(
                emptyList(),
                emptyList(),
                emptyList(),
                emptyList(),
                emptyList(),
                emptyList(),
            )
        }
    }

    val exhausted: Boolean get() = budget.exhausted

    override fun symbol(id: SymbolId): Symbol? = bounded.symbol(id)

    fun flowSymbol(id: SymbolId): Symbol? = symbol(id)?.takeIf { flowKind(it) != null }

    override fun structure(): WorkspaceStructure = workspace

    override fun symbols(query: SymbolQuery): List<Symbol> = symbolIds(query).mapNotNull { symbol(it) }

    fun symbolIds(query: SymbolQuery): List<SymbolId> = symbolRows(query).map { it.id }.distinct().sortedBy { it.value }

    /** Query rows are selection metadata; declarations used by a walk are resolved separately by id. */
    fun symbolRows(query: SymbolQuery): List<Symbol> = queries.getOrPut(query) {
        if (budget.take()) {
            source.symbols(query)
        } else {
            emptyList()
        }
    }

    override fun outgoing(node: NodeRef, kinds: Set<RelationKind>): List<Relationship> {
        val id = (node as NodeRef.OfSymbol).id
        return leaving.getOrPut(id) { bounded.outgoing(id, this.kinds) }
            .filter { kinds.isEmpty() || it.kind in kinds }
    }

    override fun incoming(node: NodeRef, kinds: Set<RelationKind>): List<Relationship> {
        val id = (node as NodeRef.OfSymbol).id
        return entering.getOrPut(id) { bounded.incoming(id, this.kinds) }
            .filter { kinds.isEmpty() || it.kind in kinds }
    }

    override fun relationships(query: RelationshipQuery): List<Relationship> =
        if (budget.take()) source.relationships(query) else emptyList()
}
