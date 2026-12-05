package io.github.krosstack.kscope.service.map.explorer.uses

import io.github.krosstack.kscope.service.map.explorer.ExplorerIndex
import io.github.krosstack.kscope.service.map.explorer.link.ExplorerRelations
import io.github.krosstack.kscope.service.map.explorer.link.LinkDirection
import io.github.krosstack.kscope.service.map.explorer.link.LinkProvenance
import io.github.krosstack.kscope.service.map.explorer.link.RowLimit
import io.github.krosstack.kscope.service.map.explorer.link.relationContext
import io.github.krosstack.kscope.service.map.explorer.tree.ExplorerBranch

internal class TreeUses(private val index: ExplorerIndex, private val selection: ExplorerBranch) {
    private val places by lazy { index.places }
    private val provenance by lazy { LinkProvenance(index) }
    private val relations by lazy { ExplorerRelations(index) }

    fun answer(limit: RowLimit = RowLimit.FIRST): ExplorerUses {
        val peers = TreePeers(index, selection)
        return ExplorerUses(
            usedBy = UsesSides.side(
                entries(peers.usedBy, LinkDirection.INCOMING),
                LinkDirection.INCOMING,
                limit = limit,
            ),
            uses = UsesSides.side(
                entries(peers.uses, LinkDirection.OUTGOING) + libraries(peers.libraries),
                LinkDirection.OUTGOING,
                limit = limit,
            ),
        )
    }

    fun hasRows(): Boolean = index.treeUses.hasRows(selection)

    private fun isOnlyTestPeer(positions: List<Int>, direction: LinkDirection): Boolean =
        positions.map { index.data.edges.relationships[it] }.filter { TreePeerRules.isShown(it.kind) }
            .all { provenance.isPeerTestCode(it, direction) }

    private fun hasShown(positions: List<Int>): Boolean =
        positions.any { TreePeerRules.isShown(index.data.edges.relationships[it].kind) }

    private fun entries(peers: Map<ExplorerBranch, List<Int>>, direction: LinkDirection): List<UsesEntry> =
        peers.filterValues(::hasShown).map { (peer, positions) -> entry(peer, positions, direction) }

    private fun entry(peer: ExplorerBranch, positions: List<Int>, direction: LinkDirection): UsesEntry {
        val facts = relations.facts(positions)
        val short = facts.short(relationContext(peer))
        val file = peer.takeIf { it.kind == "file" }?.let(places::file)
        val repository = places.otherRepository(selection, peer).takeIf { file?.module != null }
        return UsesEntry(
            row = UsesRow(
                node = peer.id,
                name = if (peer.kind == "module") places.moduleName(peer) else peer.label,
                icon = peer.kind,
                counts = short.counts,
                tags = short.tags,
            ),
            weight = facts.uses + if (facts.isDeclared) 1 else 0,
            isTest = isOnlyTestPeer(positions, direction),
            module = file?.module,
            repository = repository,
            group = file?.takeIf { it.module != null }?.group.orEmpty(),
        )
    }

    private fun libraries(peers: Map<String?, List<Int>>): List<UsesEntry> = peers.filterValues(::hasShown)
        .map { (library, positions) ->
            val facts = relations.facts(positions)
            val short = facts.short(relationContext())
            UsesEntry(
                row = UsesRow(name = library ?: "Outside", icon = "library", counts = short.counts, tags = short.tags),
                weight = facts.uses + if (facts.isDeclared) 1 else 0,
                isTest = isOnlyTestPeer(positions, LinkDirection.OUTGOING),
                module = library,
                group = libraryUsesGroup(library),
                isOutside = true,
            )
        }
}
