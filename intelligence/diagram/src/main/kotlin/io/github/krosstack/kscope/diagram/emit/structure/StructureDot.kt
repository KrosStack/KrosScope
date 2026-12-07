package io.github.krosstack.kscope.diagram.emit.structure

import io.github.krosstack.kscope.diagram.Diagram
import io.github.krosstack.kscope.diagram.DiagramEdge
import io.github.krosstack.kscope.diagram.DiagramKind
import io.github.krosstack.kscope.diagram.DiagramNode
import io.github.krosstack.kscope.diagram.DrawnState
import io.github.krosstack.kscope.diagram.emit.dotEscape
import io.github.krosstack.kscope.diagram.layers.LayerEdge
import io.github.krosstack.kscope.diagram.layers.LayerNode
import io.github.krosstack.kscope.diagram.layers.Layers

public object StructureDot {
    public fun render(diagram: Diagram): String = buildString {
        appendLine("digraph diagram {")
        appendLine("  graph [label=\"${diagram.title.dotEscape()}\", labelloc=t];")
        appendLine("  rankdir=${if (diagram.kind == DiagramKind.MODULES) "TB" else "LR"};")
        appendNodes(diagram)
        diagram.reasons.forEach { reason ->
            val label = reason.structureLabel().dotEscape()
            appendLine("  ${reason.id} [label=\"$label\", shape=box, style=dotted];")
        }
        val reasonIds = diagram.reasons.map { it.id }.toSet()
        diagram.edges.forEach { appendEdge(it, diagram.kind, reasonIds) }
        appendIsolationLink(diagram)
        appendLine("}")
        (diagram.legend + StructureComments.counts(diagram)).forEach { appendLine("// ${it.commentLine()}") }
    }

    private fun StringBuilder.appendNodes(diagram: Diagram) {
        val connected = diagram.edges.flatMap { listOf(it.from, it.to) }.toSet()
        val nodes = diagram.nodes.filter { connected.isEmpty() || it.id in connected }
        val groupByNode = diagram.groups.flatMap { group -> group.members.map { it to group.id } }.toMap()
        val membersByGroup = nodes.groupBy { groupByNode[it.id] }
        membersByGroup[null].orEmpty().forEach { appendNode(it, "  ") }
        diagram.groups.forEach { group ->
            val members = membersByGroup[group.id].orEmpty()
            if (members.isNotEmpty()) {
                appendLine("  subgraph cluster_${group.id} {")
                appendLine("    label=\"${group.label.dotEscape()}\";")
                members.forEach { appendNode(it, "    ") }
                appendLine("  }")
            }
        }
        val isolated = diagram.nodes.filter { connected.isNotEmpty() && it.id !in connected }
        if (isolated.isNotEmpty()) {
            appendLine("  subgraph cluster_none {")
            appendLine("    label=\"not connected\";")
            isolated.forEach { appendNode(it, "    ") }
            appendLine("  }")
        }
    }

    private fun StringBuilder.appendIsolationLink(diagram: Diagram) {
        val connected = diagram.edges.flatMap { listOf(it.from, it.to) }.toSet()
        val isolated = diagram.nodes.firstOrNull { connected.isNotEmpty() && it.id !in connected } ?: return
        val nodes = diagram.nodes.filter { it.id in connected }
        val ids = nodes.map { it.id }.toSet()
        val layers = Layers.of(
            nodes.map { LayerNode(it.id, it.label) },
            diagram.edges.filter { it.from in ids && it.to in ids }.map { LayerEdge(it.from, it.to) },
        )
        val source = nodes.maxByOrNull { layers.layerOf(it.id) ?: 0 } ?: return
        appendLine("  ${source.id} -> ${isolated.id} [style=invis];")
    }

    private fun StringBuilder.appendNode(node: DiagramNode, indent: String) {
        val label = node.label.dotEscape() + if (node.kind == "group") {
            "\\n" + counted(node.modules, "module").dotEscape()
        } else {
            ""
        }
        val selected = if (node.selected) ", penwidth=3" else ""
        appendLine("$indent${node.id} [label=\"$label\"$selected];")
    }

    private fun StringBuilder.appendEdge(edge: DiagramEdge, kind: DiagramKind, reasonIds: Set<String>) {
        val style = when {
            edge.to in reasonIds -> "dotted"
            edge.isCycle -> "bold"
            edge.isTest || (kind == DiagramKind.COMPONENTS && edge.weakest != DrawnState.EXACT) -> "dashed"
            else -> "solid"
        }
        val words = edge.words?.let { ", label=\"${it.dotEscape()}\"" }.orEmpty()
        appendLine("  ${edge.from} -> ${edge.to} [style=$style$words];")
    }
}
