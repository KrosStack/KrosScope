package io.github.krosstack.kscope.service.map.explorer.uses

import io.github.krosstack.kscope.service.map.edges.EdgeTable
import io.github.krosstack.kscope.service.map.explorer.declaration.ExplorerDeclarations
import io.github.krosstack.kscope.service.map.explorer.tree.ExplorerBranch
import io.github.krosstack.kscope.service.map.explorer.tree.ExplorerTreeIndex

internal class TreeUsesIndex(tree: ExplorerTreeIndex, edges: EdgeTable, declarations: ExplorerDeclarations) {
    private val rows = BooleanArray(tree.root.end)

    init {
        edges.relationships.forEachIndexed { position, link ->
            val from = tree.placements.getOrNull(edges.fromNodes[position])
            val to = tree.placements.getOrNull(edges.toNodes[position])
            if (TreePeerRules.isShown(link.kind) && from != null) {
                if (to != null) {
                    markCrossing(from, to)
                    markCrossing(to, from)
                } else if (TreePeerRules.library(link, to, declarations) != null) {
                    markLibrary(from)
                }
            }
        }
    }

    fun hasRows(branch: ExplorerBranch): Boolean = rows[branch.start]

    private fun markCrossing(inside: ExplorerBranch, outside: ExplorerBranch) {
        val levels = TreePeerRules.levels(outside)
        var branch: ExplorerBranch? = inside
        while (branch != null && !branch.contains(outside)) {
            if (TreePeerRules.peer(branch, levels) != null) rows[branch.start] = true
            branch = branch.parent
        }
    }

    private fun markLibrary(inside: ExplorerBranch) {
        generateSequence(inside) { it.parent }.forEach { branch ->
            if (TreePeerRules.canSelect(branch)) rows[branch.start] = true
        }
    }
}
