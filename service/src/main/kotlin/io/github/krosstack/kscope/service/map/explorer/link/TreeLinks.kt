package io.github.krosstack.kscope.service.map.explorer.link

import io.github.krosstack.kscope.service.map.explorer.ExplorerIndex
import io.github.krosstack.kscope.service.map.explorer.tree.ExplorerBranch

internal class TreeLinks(private val index: ExplorerIndex) {
    fun forEachLink(collect: (Int, ExplorerBranch, ExplorerBranch?) -> Unit) {
        val edges = index.data.edges
        for (position in edges.relationships.indices) {
            val from = index.tree.placements.getOrNull(edges.fromNodes[position])
            val to = index.tree.placements.getOrNull(edges.toNodes[position])
            if (from != null) collect(position, from, to)
        }
    }
}
