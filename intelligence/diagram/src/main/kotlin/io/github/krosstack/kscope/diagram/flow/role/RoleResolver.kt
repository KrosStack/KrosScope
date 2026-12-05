package io.github.krosstack.kscope.diagram.flow.role

import io.github.krosstack.kscope.diagram.flow.declaringType
import io.github.krosstack.kscope.model.Symbol
import io.github.krosstack.kscope.model.SymbolId
import io.github.krosstack.kscope.spi.graph.GraphReader

public class RoleResolver(private val reader: GraphReader) {
    private val owners = mutableMapOf<SymbolId, Symbol?>()

    public fun resolve(symbol: Symbol): RoleProof {
        val own = roleOf(symbol)
        if (own.role != Role.FUNCTION) return own
        val owner = declaringType(symbol)?.let { load(it.id) }
        return roleOf(symbol, owner)
    }

    private fun load(id: SymbolId): Symbol? {
        if (!owners.containsKey(id)) owners[id] = reader.symbol(id)
        return owners[id]
    }
}
