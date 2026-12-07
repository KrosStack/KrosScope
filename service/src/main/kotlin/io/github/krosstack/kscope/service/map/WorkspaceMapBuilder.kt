package io.github.krosstack.kscope.service.map

import io.github.krosstack.kscope.model.NodeRef
import io.github.krosstack.kscope.model.RelationKind
import io.github.krosstack.kscope.model.Resolution
import io.github.krosstack.kscope.model.SymbolOrigin
import io.github.krosstack.kscope.service.map.edges.EdgeScan
import io.github.krosstack.kscope.service.map.edges.NodeLists
import io.github.krosstack.kscope.service.map.tree.MapFacts
import io.github.krosstack.kscope.service.map.tree.MapTreeBuilder
import io.github.krosstack.kscope.service.map.tree.NONE
import io.github.krosstack.kscope.service.map.tree.NodeIndex
import io.github.krosstack.kscope.service.map.tree.SymbolPlacer
import io.github.krosstack.kscope.service.map.tree.TreeNode
import java.time.Clock

/** Copies one index's facts into an immutable map and records the snapshot's creation instant. */
internal class WorkspaceMapBuilder(private val facts: MapFacts, private val clock: Clock = Clock.systemUTC()) {
    fun build(): WorkspaceMap {
        val tree = MapTreeBuilder(facts, externalCoordinates()).build()
        val symbolNodes = SymbolPlacer(tree.index, facts.symbols).place()
        val index = NodeIndex(tree.index, symbolNodes)
        val scan = EdgeScan(facts.relationships, index)
        val symbolLists = NodeLists.group(tree.nodes.size, symbolNodes.nodes)
        val nodes = tree.nodes.map { node -> node.toMapNode(symbolLists.size(node.position)) }
        val overview = MapOverview(
            workspace = facts.workspace,
            level = facts.level,
            nodes = nodes,
        )
        val ids = nodes.withIndex().associate { it.value.id to it.index }
        val data = MapData(ids, index, facts.symbols, scan.table(), clock.instant(), facts)
        return WorkspaceMap(overview, data)
    }

    private fun externalCoordinates(): Set<String> = buildSet {
        facts.relationships.filter { it.kind != RelationKind.CONTAINS }.forEach { relationship ->
            externalOf(relationship.from)?.let(::add)
            (relationship.resolution as? Resolution.Resolved)?.let { externalOf(it.target) }?.let(::add)
        }
        facts.symbols.filter { it.declaration == null }.forEach { symbol ->
            (symbol.origin as? SymbolOrigin.Library)?.coordinate?.let(::add)
        }
    }

    private fun externalOf(ref: NodeRef): String? = (ref as? NodeRef.OfExternal)?.coordinate
}

private fun TreeNode.toMapNode(symbols: Int) = MapNode(
    id = id,
    parent = parent?.position ?: NONE,
    type = type,
    label = label,
    lines = facts.lines,
    symbols = symbols,
    category = facts.category,
    path = facts.path,
)
