package io.github.krosstack.kscope.service.map.explorer.hierarchy

import io.github.krosstack.kscope.diagram.relation.relationCount
import io.github.krosstack.kscope.model.NodeRef
import io.github.krosstack.kscope.model.RelationKind
import io.github.krosstack.kscope.model.Relationship
import io.github.krosstack.kscope.model.Resolution
import io.github.krosstack.kscope.service.map.explorer.ExplorerIndex
import io.github.krosstack.kscope.service.map.explorer.declaration.ExplorerDeclaration
import io.github.krosstack.kscope.service.map.explorer.link.ExplorerNames
import io.github.krosstack.kscope.service.map.explorer.link.LinkDirection
import io.github.krosstack.kscope.service.map.explorer.link.countNumber

internal class HierarchyOverrides(private val index: ExplorerIndex, id: String) {
    private val members = index.links.members(id).map { it.symbol.id.value }.toSet()
    private val boxes = HierarchyBoxes(index)

    fun overriding(): List<HierarchyOverride> = groups(index.links.outgoing(members), LinkDirection.OUTGOING)

    fun overridesOf(): List<HierarchyOverride> = groups(index.links.incoming(members), LinkDirection.INCOMING)

    private fun groups(links: Sequence<Relationship>, direction: LinkDirection): List<HierarchyOverride> {
        val pairs = links.filter { it.kind == RelationKind.OVERRIDES }.mapNotNull { pair(it, direction) }.distinct()
        val groups = pairs.groupBy({ it.first }, { it.second })
        val labels = ExplorerNames.memberLabels(groups.keys.toList())
        return groups.map { (pivot, peers) ->
            val unit = when (direction) {
                LinkDirection.INCOMING -> "override"
                LinkDirection.OUTGOING -> "overridden"
            }
            HierarchyOverride(
                symbol = pivot.symbol.id.value,
                node = pivot.branch?.id,
                name = labels.getValue(pivot.symbol.id.value),
                role = boxes.declaration(pivot).role ?: pivot.role.role,
                count = count(peers.size, direction, unit),
                others = others(peers),
            )
        }.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER, HierarchyOverride::name).thenBy { it.symbol })
    }

    private fun pair(link: Relationship, direction: LinkDirection): Pair<ExplorerDeclaration, NodeRef>? {
        val from = link.from
        val target = (link.resolution as? Resolution.Resolved)?.target
        val ends = when (direction) {
            LinkDirection.OUTGOING -> from to target
            LinkDirection.INCOMING -> target to from
        }
        val pivotId = (ends.first as? NodeRef.OfSymbol)?.id?.value
        val pivot = index.declarations.byId[pivotId]?.takeIf { it.symbol.id.value in members }
        val other = ends.second?.takeUnless { (it as? NodeRef.OfSymbol)?.id?.value in members }
        return if (pivot != null && other != null) pivot to other else null
    }

    private fun others(peers: List<NodeRef>): List<HierarchyBox> {
        val declarations = peers.mapNotNull { (it as? NodeRef.OfSymbol)?.id }
            .associateWith { index.declarations.byId[it.value] }
        val labels = ExplorerNames.peerLabels(declarations)
        return peers.mapNotNull { ref ->
            boxes.resolved(ref)?.let { box ->
                val id = (ref as? NodeRef.OfSymbol)?.id?.value
                labels[id]?.let { box.copy(name = it) } ?: box
            }
        }.sortedWith(HierarchyBoxes.order)
    }

    private fun count(size: Int, direction: LinkDirection, unit: String): String = when (direction) {
        LinkDirection.OUTGOING -> "${countNumber(size)} $unit"
        LinkDirection.INCOMING -> relationCount(size, unit)
    }
}
