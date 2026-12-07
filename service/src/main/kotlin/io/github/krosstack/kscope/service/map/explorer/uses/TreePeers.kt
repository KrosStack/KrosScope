package io.github.krosstack.kscope.service.map.explorer.uses

import io.github.krosstack.kscope.service.map.explorer.ExplorerIndex
import io.github.krosstack.kscope.service.map.explorer.link.TreeLinks
import io.github.krosstack.kscope.service.map.explorer.tree.ExplorerBranch

internal class TreePeers(index: ExplorerIndex, private val selection: ExplorerBranch) {
    val usedBy = linkedMapOf<ExplorerBranch, MutableList<Int>>()
    val uses = linkedMapOf<ExplorerBranch, MutableList<Int>>()
    val libraries = linkedMapOf<String?, MutableList<Int>>()

    init {
        TreeLinks(index).forEachLink { position, from, to ->
            val link = index.data.edges.relationships[position]
            if (to != null) collect(position, from, to)
            val library = TreePeerRules.library(link, to, index.declarations)
            if (library != null && selection.contains(from)) {
                libraries.getOrPut(library.library) { mutableListOf() }.add(position)
            }
        }
    }

    private fun collect(position: Int, from: ExplorerBranch, to: ExplorerBranch) {
        val fromInside = selection.contains(from)
        val toInside = selection.contains(to)
        if (fromInside != toInside) {
            val other = if (fromInside) to else from
            val peer = TreePeerRules.peer(selection, TreePeerRules.levels(other))
            if (peer != null) {
                val side = if (fromInside) uses else usedBy
                side.getOrPut(peer) { mutableListOf() }.add(position)
            }
        }
    }
}
