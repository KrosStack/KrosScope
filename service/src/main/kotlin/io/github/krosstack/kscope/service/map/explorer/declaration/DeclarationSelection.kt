package io.github.krosstack.kscope.service.map.explorer.declaration

import io.github.krosstack.kscope.service.map.explorer.ExplorerIndex

internal fun ExplorerIndex.declarationAt(node: String, symbol: String): ExplorerDeclaration? {
    val branch = tree.nodes[node]
    return declarations.byId[symbol]?.takeIf { declaration ->
        branch != null && declaration.branch?.let(branch::contains) == true
    }
}
