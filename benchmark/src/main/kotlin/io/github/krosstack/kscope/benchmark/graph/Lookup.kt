package io.github.krosstack.kscope.benchmark.graph

import io.github.krosstack.kscope.model.Symbol
import io.github.krosstack.kscope.model.SymbolId

/** What a search for the symbol of an address found. */
internal sealed interface Lookup {
    data class Single(val symbol: Symbol, val approximateLine: Boolean) : Lookup

    data class Missing(val reason: UnmappedReason) : Lookup
}

internal data class OverloadCandidates(val symbols: List<Symbol>, val unresolved: Set<SymbolId> = emptySet())
