package io.github.krosstack.kscope.service.map.explorer.link

import io.github.krosstack.kscope.model.NodeRef
import io.github.krosstack.kscope.model.RelationKind
import io.github.krosstack.kscope.model.Relationship
import io.github.krosstack.kscope.model.Resolution
import io.github.krosstack.kscope.service.map.edges.EdgeTable
import io.github.krosstack.kscope.service.map.edges.NodeLists

/**
 * Positions of all stored links by source, by resolved target and by kind, each list in stored order, including
 * containment and ends outside the symbol table. Built lazily by ExplorerIndex in one edge-table pass on the first
 * graph endpoint, kind or declaration-link lookup; shared by every reader and request on that snapshot.
 */
internal class SnapshotLinks(private val edges: EdgeTable) {
    private val positions = mutableMapOf<NodeRef, Int>()
    private val outgoing: NodeLists
    private val incoming: NodeLists
    private val byKind: NodeLists

    init {
        val from = IntArray(edges.relationships.size)
        val to = IntArray(edges.relationships.size) { -1 }
        val kinds = IntArray(edges.relationships.size)
        edges.relationships.forEachIndexed { position, link ->
            from[position] = positionOf(link.from)
            kinds[position] = link.kind.ordinal
            (link.resolution as? Resolution.Resolved)?.target?.let { to[position] = positionOf(it) }
        }
        outgoing = NodeLists.group(positions.size, from)
        incoming = NodeLists.group(positions.size, to)
        byKind = NodeLists.group(RelationKind.entries.size, kinds)
    }

    fun outgoing(node: NodeRef): Sequence<Relationship> = links(outgoing, node)

    fun incoming(node: NodeRef): Sequence<Relationship> = links(incoming, node)

    fun ofKinds(kinds: Set<RelationKind>): Sequence<Relationship> = kinds
        .flatMap { byKind.items(it.ordinal).asIterable() }.sorted().asSequence()
        .map { edges.relationships[it] }

    private fun positionOf(node: NodeRef): Int = positions.getOrPut(node) { positions.size }

    private fun links(lists: NodeLists, node: NodeRef): Sequence<Relationship> = positions[node]?.let {
        lists.items(it).asSequence().map { position -> edges.relationships[position] }
    }.orEmpty()
}
