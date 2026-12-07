package io.github.krosstack.kscope.diagram.flow.read

import io.github.krosstack.kscope.model.NodeRef
import io.github.krosstack.kscope.model.RelationKind
import io.github.krosstack.kscope.model.Relationship
import io.github.krosstack.kscope.model.Symbol
import io.github.krosstack.kscope.model.SymbolId
import io.github.krosstack.kscope.spi.graph.GraphReader

internal class BoundedReader(private val reader: GraphReader, private val budget: ReadBudget) {
    private val symbols = HashMap<SymbolId, Symbol?>()

    fun symbol(id: SymbolId): Symbol? = when {
        symbols.containsKey(id) -> symbols[id]
        budget.take() -> reader.symbol(id).also { symbols[id] = it }
        else -> null
    }

    /** Reads every kind and filters here: a kind filter makes the store scan its kind index instead of the node. */
    fun outgoing(id: SymbolId, kinds: Set<RelationKind>): List<Relationship> {
        if (!budget.take()) return emptyList()
        return reader.outgoing(NodeRef.OfSymbol(id), emptySet()).filter { it.kind in kinds }
    }

    fun incoming(id: SymbolId, kinds: Set<RelationKind>): List<Relationship> {
        if (!budget.take()) return emptyList()
        return reader.incoming(NodeRef.OfSymbol(id), emptySet()).filter { it.kind in kinds }
    }
}
