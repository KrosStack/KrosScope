package io.github.krosstack.kscope.service.map.explorer.uses

import io.github.krosstack.kscope.service.map.explorer.ExplorerIndex
import io.github.krosstack.kscope.service.map.explorer.declaration.ExplorerDeclaration
import io.github.krosstack.kscope.service.map.explorer.link.LinkDirection
import io.github.krosstack.kscope.service.map.explorer.link.RowLimit
import io.github.krosstack.kscope.service.map.explorer.tree.ExplorerBranch

internal class UsesSelection(private val index: ExplorerIndex) {
    fun answer(node: String, symbol: String?, limit: RowLimit): ExplorerUses? {
        val branch = index.tree.nodes[node] ?: return null
        val declaration = symbol?.let(index.declarations.byId::get)
        return when {
            symbol == null -> tree(branch, limit)

            declaration != null && declaration.branch?.let(branch::contains) == true ->
                DeclarationUses(index, declaration).answer(limit)

            else -> null
        }
    }

    fun hasRows(branch: ExplorerBranch): Boolean = TreePeerRules.canSelect(branch) && TreeUses(index, branch).hasRows()

    fun hasRows(declaration: ExplorerDeclaration): Boolean = declaration.branch != null &&
        DeclarationUses(index, declaration).hasRows()

    private fun tree(branch: ExplorerBranch, limit: RowLimit): ExplorerUses = if (TreePeerRules.canSelect(branch)) {
        TreeUses(index, branch).answer(limit)
    } else {
        ExplorerUses(
            UsesSides.side(emptyList(), LinkDirection.INCOMING),
            UsesSides.side(emptyList(), LinkDirection.OUTGOING),
        )
    }
}
