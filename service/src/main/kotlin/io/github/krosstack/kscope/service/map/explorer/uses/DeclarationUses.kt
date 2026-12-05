package io.github.krosstack.kscope.service.map.explorer.uses

import io.github.krosstack.kscope.diagram.relation.LinkWords
import io.github.krosstack.kscope.diagram.relation.RelationTag
import io.github.krosstack.kscope.diagram.relation.relationCount
import io.github.krosstack.kscope.service.map.explorer.ExplorerIndex
import io.github.krosstack.kscope.service.map.explorer.declaration.ExplorerDeclaration
import io.github.krosstack.kscope.service.map.explorer.link.ExplorerNames
import io.github.krosstack.kscope.service.map.explorer.link.LinkDirection
import io.github.krosstack.kscope.service.map.explorer.link.RowLimit
import io.github.krosstack.kscope.service.map.explorer.link.SymbolLabels
import io.github.krosstack.kscope.service.map.explorer.link.place

internal class DeclarationUses(index: ExplorerIndex, private val selection: ExplorerDeclaration) {
    private val peers = DeclarationPeers(index, selection)
    private val places = index.places

    fun answer(limit: RowLimit = RowLimit.FIRST): ExplorerUses = ExplorerUses(
        usedBy = UsesSides.side(
            entries(peers.incoming(), LinkDirection.INCOMING),
            LinkDirection.INCOMING,
            limit = limit,
        ),
        uses = UsesSides.side(
            entries(peers.outgoing(), LinkDirection.OUTGOING),
            LinkDirection.OUTGOING,
            peers.outside(),
            limit,
        ),
    )

    fun hasRows(): Boolean = peers.incoming().isNotEmpty() || peers.outgoing().isNotEmpty() || peers.outside() != null

    private fun entries(peers: List<DeclarationPeer>, direction: LinkDirection): List<UsesEntry> {
        val labels = ExplorerNames.peerLabels(peers.associate { it.id to it.declaration })
        return peers.map { peer ->
            val declaration = peer.declaration
            if (declaration == null) {
                outside(peer, labels.getValue(peer.id.value), direction)
            } else {
                entry(peer, declaration, labels, direction)
            }
        }
    }

    private fun entry(
        peer: DeclarationPeer,
        declaration: ExplorerDeclaration,
        labels: Map<String, String>,
        direction: LinkDirection,
    ): UsesEntry {
        val module = places.modules.of(declaration)
        val place = declaration.place()
        return UsesEntry(
            row = UsesRow(
                symbol = place?.symbol,
                node = place?.node,
                name = labels.getValue(declaration.symbol.id.value),
                role = places.role(declaration),
                counts = counts(peer),
                tags = tags(peer, direction),
            ),
            weight = peer.weight,
            isTest = places.isTest(declaration),
            module = module?.let(places.modules::name),
            repository = places.otherRepository(selection.branch, declaration.branch),
            group = module?.id?.value.orEmpty(),
        )
    }

    private fun outside(peer: DeclarationPeer, name: String, direction: LinkDirection): UsesEntry {
        val labels = SymbolLabels(peer.id)
        return UsesEntry(
            row = UsesRow(name = name, icon = "library", counts = counts(peer), tags = tags(peer, direction)),
            weight = peer.weight,
            isTest = false,
            module = labels.library,
            group = libraryUsesGroup(labels.library),
            isOutside = true,
        )
    }

    private fun counts(peer: DeclarationPeer): List<String> =
        if (peer.uses > 0) listOf(relationCount(peer.uses, "use")) else emptyList()

    private fun tags(peer: DeclarationPeer, direction: LinkDirection): List<RelationTag> = usesStructuralKinds
        .filter { it in peer.kinds }.map { kind ->
            val title = when (direction) {
                LinkDirection.INCOMING -> LinkWords.incoming(kind)
                LinkDirection.OUTGOING -> LinkWords.outgoing(kind)
            }
            RelationTag(kind.name.lowercase(), title)
        }
}
