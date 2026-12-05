package io.github.krosstack.kscope.diagram.flow.walk

import io.github.krosstack.kscope.diagram.flow.FlowKind
import io.github.krosstack.kscope.diagram.flow.flowKind
import io.github.krosstack.kscope.diagram.flow.precedence
import io.github.krosstack.kscope.diagram.flow.read.sourceSymbol
import io.github.krosstack.kscope.model.Relationship
import io.github.krosstack.kscope.model.Symbol
import io.github.krosstack.kscope.model.SymbolCategory
import io.github.krosstack.kscope.model.SymbolFlag
import io.github.krosstack.kscope.model.SymbolId

private const val EXTRA_STARTER_LOOKUPS = 8

internal class StarterCandidates(private val reader: FlowReader) {
    private var lookups = 0
    private var allowance = 0

    fun choose(candidates: List<Relationship>, limit: Int): Starters {
        val drawn = linkedMapOf<SymbolId, Starter>()
        allowance = minOf(Int.MAX_VALUE.toLong(), limit.toLong() + EXTRA_STARTER_LOOKUPS).toInt()
        val tests = mutableSetOf<SymbolId>()
        val more = candidates.mapNotNull { it.sourceSymbol() }.toMutableSet()
        val pending = candidates.iterator()
        while (pending.hasNext() && canChoose(drawn, limit) && canRead()) {
            val candidate = pending.next()
            val id = checkNotNull(candidate.sourceSymbol())
            val symbol = lookup(id)
            when {
                symbol == null -> more.remove(id)

                SymbolFlag.TEST in symbol.flags -> {
                    tests += id
                    more.remove(id)
                }

                else -> if (include(symbol, candidate, drawn, limit)) more.remove(id)
            }
        }
        return Starters(drawn.values.toList(), tests, more)
    }

    private fun canChoose(drawn: Map<SymbolId, Starter>, limit: Int): Boolean =
        drawn.size < limit || drawn.values.any { it.symbol.kind.category == SymbolCategory.TYPE }

    private fun include(
        symbol: Symbol,
        candidate: Relationship,
        drawn: MutableMap<SymbolId, Starter>,
        limit: Int,
    ): Boolean {
        val shown = starter(symbol)
        val previous = drawn[shown?.id]
        val canDraw = shown != null && (previous != null || drawn.size < limit)
        if (shown != null && canDraw) {
            val sources = previous?.sources.orEmpty() + symbol.id
            val how = checkNotNull(candidate.stepKind())
            val strongest = previous?.how?.takeIf { it.precedence <= how.precedence } ?: how
            drawn[shown.id] = Starter(shown, strongest, sources)
        }
        return canDraw
    }

    private fun lookup(id: SymbolId): Symbol? {
        lookups++
        return reader.symbol(id)
    }

    private fun canRead(): Boolean = lookups < allowance && !reader.exhausted

    private fun starter(symbol: Symbol): Symbol? {
        if (flowKind(symbol) != null) return symbol
        val owner = symbol.container.takeIf { symbol.kind.category == SymbolCategory.CALLABLE }
        return if (owner != null && canRead()) {
            lookup(owner)?.takeIf { flowKind(it) == FlowKind.TYPE }
        } else {
            null
        }
    }
}
