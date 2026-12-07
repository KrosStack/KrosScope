package io.github.krosstack.kscope.spi.graph

import io.github.krosstack.kscope.model.Symbol
import io.github.krosstack.kscope.model.SymbolId

public interface SymbolLookup {
    public fun symbol(id: SymbolId): Symbol?

    public fun symbols(query: SymbolQuery): List<Symbol>

    /** The preferred symbols in the order of the distinct [ids], omitting absent ids. */
    public fun symbolsById(ids: List<SymbolId>): List<Symbol> = ids.distinct().mapNotNull(::symbol)
}
