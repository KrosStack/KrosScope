package io.github.krosstack.kscope.service.map.explorer.search

import io.github.krosstack.kscope.model.SymbolCategory

internal object SearchOrder : Comparator<SearchCandidate> {
    private val order = compareBy<SearchCandidate> { it.closeness }
        .thenBy { kindRank(it) }
        .thenBy { it.declaration.isTest }
        .thenBy { it.declaration.name.name.length }
        .thenBy(String.CASE_INSENSITIVE_ORDER) { it.declaration.name.name }
        .thenBy(String.CASE_INSENSITIVE_ORDER) { it.declaration.branch?.raw?.path.orEmpty() }
        .thenBy { it.declaration.symbol.declaration?.range?.startLine ?: 0 }
        .thenBy { it.declaration.symbol.id.value }

    override fun compare(left: SearchCandidate, right: SearchCandidate): Int = order.compare(left, right)

    private fun kindRank(candidate: SearchCandidate): Int = when (candidate.declaration.symbol.kind.category) {
        SymbolCategory.TYPE -> 0
        SymbolCategory.VARIABLE -> 2
        else -> 1
    }
}
