package io.github.krosstack.kscope.service.map.explorer.task

import io.github.krosstack.kscope.retrieval.RankedSymbol
import io.github.krosstack.kscope.service.map.explorer.ExplorerIndex
import io.github.krosstack.kscope.service.map.explorer.declaration.memberSuffixes
import io.github.krosstack.kscope.service.map.explorer.selection.displayName

internal class TaskDeclarations(private val index: ExplorerIndex) {
    fun of(symbols: List<RankedSymbol>): Map<String, List<TaskDeclaration>> = symbols.mapNotNull {
        index.declarations.byId[it.symbol.id.value]
    }.filter { it.branch?.kind == "file" }.groupBy { checkNotNull(it.branch).id }.mapValues { (node, ranked) ->
        val suffixes = memberSuffixes(index.declarations.byNode[node].orEmpty())
        ranked.map { declaration ->
            TaskDeclaration(
                node = node,
                symbol = declaration.symbol.id.value,
                name = displayName(declaration.name.displayName) + suffixes[declaration.symbol.id.value].orEmpty(),
                role = index.places.role(declaration),
            )
        }
    }
}
