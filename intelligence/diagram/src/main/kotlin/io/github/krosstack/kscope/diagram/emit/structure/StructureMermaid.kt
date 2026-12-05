package io.github.krosstack.kscope.diagram.emit.structure

import io.github.krosstack.kscope.diagram.Diagram
import io.github.krosstack.kscope.diagram.DiagramEdge
import io.github.krosstack.kscope.diagram.DiagramKind
import io.github.krosstack.kscope.diagram.DiagramNode
import io.github.krosstack.kscope.diagram.DrawnState
import io.github.krosstack.kscope.diagram.emit.dotEscape
import io.github.krosstack.kscope.diagram.emit.mermaidEscape
import io.github.krosstack.kscope.diagram.layers.LayerEdge
import io.github.krosstack.kscope.diagram.layers.LayerNode
import io.github.krosstack.kscope.diagram.layers.Layers

public object StructureMermaid {
    public fun render(diagram: Diagram): String = buildString {
        appendLine("---")
        appendLine("title: \"${diagram.title.dotEscape()}\"")
        appendLine("config:")
        appendLine("  theme: neutral")
        appendLine("---")
        appendLine("flowchart ${if (diagram.kind == DiagramKind.MODULES) "TB" else "LR"}")
        appendNodes(diagram)
        diagram.reasons.forEach { reason ->
            val label = reason.structureLabel().mermaidEscape()
            appendLine("  ${reason.id}[\"$label\"]:::reason")
        }
        val reasonIds = diagram.reasons.map { it.id }.toSet()
        diagram.edges.forEach { appendEdge(it, diagram.kind, reasonIds) }
        appendIsolationLink(diagram)
        if (diagram.reasons.isNotEmpty()) appendLine("  classDef reason stroke-dasharray:2 3")
        if (diagram.nodes.any { it.selected }) appendLine("  classDef selected stroke-width:3px")
        (diagram.legend + StructureComments.counts(diagram)).forEach { appendLine("%% ${it.commentLine()}") }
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
                appendLine("  subgraph ${group.id}[\"${group.label.mermaidEscape()}\"]")
                members.forEach { appendNode(it, "    ") }
                appendLine("  end")
            }
        }
        val isolated = diagram.nodes.filter { connected.isNotEmpty() && it.id !in connected }
        if (isolated.isNotEmpty()) {
            appendLine("  subgraph none[\"not connected\"]")
            isolated.forEach { appendNode(it, "    ") }
            appendLine("  end")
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
        appendLine("  ${source.id} ~~~ ${isolated.id}")
    }

    private fun StringBuilder.appendNode(node: DiagramNode, indent: String) {
        val label = node.label.mermaidEscape() + if (node.kind == "group") {
            "<br/>" + counted(node.modules, "module").mermaidEscape()
        } else {
            ""
        }
        val selected = if (node.selected) ":::selected" else ""
        appendLine("$indent${node.id}[\"$label\"]$selected")
    }

    private fun StringBuilder.appendEdge(edge: DiagramEdge, kind: DiagramKind, reasonIds: Set<String>) {
        val arrow = when {
            edge.to in reasonIds -> "-.->"
            edge.isCycle -> "==>"
            edge.isTest || (kind == DiagramKind.COMPONENTS && edge.weakest != DrawnState.EXACT) -> "-.->"
            else -> "-->"
        }
        val words = edge.words?.let { "|\"${it.mermaidEscape()}\"|" }.orEmpty()
        appendLine("  ${edge.from} $arrow$words ${edge.to}")
    }
}
