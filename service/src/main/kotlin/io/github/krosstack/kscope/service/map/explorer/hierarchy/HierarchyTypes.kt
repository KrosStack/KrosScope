package io.github.krosstack.kscope.service.map.explorer.hierarchy

import io.github.krosstack.kscope.diagram.relation.LinkWords
import io.github.krosstack.kscope.model.Certainty
import io.github.krosstack.kscope.model.NodeRef
import io.github.krosstack.kscope.model.RelationKind
import io.github.krosstack.kscope.model.Relationship
import io.github.krosstack.kscope.model.Resolution
import io.github.krosstack.kscope.service.map.explorer.ExplorerIndex
import io.github.krosstack.kscope.service.map.explorer.declaration.ExplorerDeclaration
import io.github.krosstack.kscope.service.map.explorer.link.ExplorerNames
import io.github.krosstack.kscope.service.map.explorer.link.LinkDirection
import io.github.krosstack.kscope.service.map.explorer.link.SymbolLabels

internal class HierarchyTypes(private val index: ExplorerIndex) {
    private val boxes = HierarchyBoxes(index)

    fun supers(id: String): List<HierarchyBox> = relations(index.links.outgoing(setOf(id)), LinkDirection.OUTGOING)

    fun subs(id: String): List<HierarchyBox> = relations(index.links.incoming(setOf(id)), LinkDirection.INCOMING)

    private fun relations(links: Sequence<Relationship>, direction: LinkDirection): List<HierarchyBox> {
        val peers = links.filter { it.kind in FAMILY_KINDS }.sortedBy { it.kind.ordinal }
            .mapNotNull { link -> peer(link, direction)?.let { it to link } }
            .groupBy({ it.first }, { it.second })
        val candidates = peers.mapNotNull { (peer, group) -> candidate(peer, group)?.let { peer to it } }
        val names = ExplorerNames.qualify(candidates.associate { (peer, box) -> peer to names(peer, box) })
        return candidates.map { (peer, box) ->
            box.copy(name = names.getValue(peer))
        }.sortedWith(HierarchyBoxes.order)
    }

    private fun names(peer: HierarchyPeer, box: HierarchyBox): List<String> {
        val id = (peer.reference as? NodeRef.OfSymbol)?.id
        val declaration = id?.value?.let(index.declarations.byId::get)
        return when {
            id == null -> listOf(box.name)
            declaration == null -> SymbolLabels(id).names
            else -> recordedNames(declaration, box.name, SymbolLabels(id).namespace)
        }
    }

    private fun recordedNames(declaration: ExplorerDeclaration, name: String, namespace: String): List<String> {
        val names = mutableListOf(name)
        val visited = hashSetOf(declaration.symbol.id)
        var owner = index.links.owner(declaration)?.let(index.links::owner)
        while (owner != null && visited.add(owner.symbol.id)) {
            names += "${owner.symbol.name}.${names.last()}"
            owner = index.links.owner(owner)
        }
        names += listOf(namespace, names.last()).filter { it.isNotEmpty() }.joinToString(".")
        return names
    }

    private fun peer(link: Relationship, direction: LinkDirection): HierarchyPeer? = when (direction) {
        LinkDirection.INCOMING -> (link.resolution as? Resolution.Resolved)?.let { HierarchyPeer(link.from) }

        LinkDirection.OUTGOING -> when (val resolution = link.resolution) {
            is Resolution.Resolved -> HierarchyPeer(resolution.target)
            is Resolution.Unresolved -> written(resolution.hint)
            is Resolution.NotAnalysed -> written(resolution.hint)
        }
    }

    private fun written(name: String): HierarchyPeer? = name.takeIf { it.isNotBlank() }
        ?.let { HierarchyPeer(writtenName = it) }

    private fun candidate(peer: HierarchyPeer, links: List<Relationship>): HierarchyBox? {
        val box = peer.reference?.let(boxes::resolved) ?: peer.writtenName?.let(boxes::outside)
        return box?.copy(
            word = LinkWords.outgoing(links.first().kind),
            isLikely = links.none { (it.resolution as? Resolution.Resolved)?.certainty == Certainty.EXACT },
        )
    }

    private companion object {
        val FAMILY_KINDS = setOf(RelationKind.EXTENDS, RelationKind.IMPLEMENTS)
    }
}
