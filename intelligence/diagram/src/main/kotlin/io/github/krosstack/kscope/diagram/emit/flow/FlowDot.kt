package io.github.krosstack.kscope.diagram.emit.flow

import io.github.krosstack.kscope.diagram.emit.dotEscape
import io.github.krosstack.kscope.diagram.flow.Flow
import io.github.krosstack.kscope.diagram.flow.FlowArrow
import io.github.krosstack.kscope.diagram.flow.FlowBox
import io.github.krosstack.kscope.diagram.flow.FlowStepKind

public object FlowDot {
    public fun render(flow: Flow): String = buildString {
        appendLine("digraph flow {")
        appendLine("  graph [label=\"${FlowReading.title(flow).dotEscape()}\", labelloc=t];")
        appendLine("  rankdir=TB;")
        appendBands(flow)
        FlowReading.arrows(flow).forEach { appendLine("  ${arrow(it)}") }
        val comments = FlowKey.chart(flow, FlowShapes::dotKey) + FlowReading.counts(flow)
        comments.forEach { appendLine("  // ${it.dotEscape()}") }
        appendLine("}")
    }

    private fun StringBuilder.appendBands(flow: Flow) {
        val stateKeys = flow.state?.boxes.orEmpty().map { it.key }.toSet()
        flow.bands.forEachIndexed { index, band ->
            appendLine("  subgraph cluster_$index {")
            appendLine("    label=\"${FlowReading.band(band).dotEscape()}\";")
            FlowReading.boxes(flow).filter { it.band == index }.sortedBy { it.row }.forEach { box ->
                appendLine("    ${box.key} [${attributes(box, stateKeys)}];")
                appendOutside(box)
            }
            appendLine("  }")
        }
    }

    private fun attributes(box: FlowBox, stateKeys: Set<String>): String = buildList {
        val label = buildList {
            box.home?.let { add(it) }
            add(FlowReading.name(box))
            FlowReading.more(box)?.let { add(it) }
        }.joinToString("\n").dotEscape()
        add("label=\"$label\"")
        add(FlowShapes.dot(box.role))
        if (box.isSelected) add("penwidth=3")
        if (box.key in stateKeys) add("color=blue")
    }.joinToString(", ")

    private fun StringBuilder.appendOutside(box: FlowBox) {
        if (box.outside.isEmpty()) return
        val label = FlowReading.outside(box.outside).dotEscape()
        appendLine("    ${box.key}_outside [label=\"$label\", shape=note, style=dashed];")
        appendLine("    ${box.key} -> ${box.key}_outside [arrowhead=none];")
    }

    private fun arrow(arrow: FlowArrow): String {
        val attributes = buildList {
            if (arrow.how != FlowStepKind.CALLS) add("label=\"${FlowWords.of(arrow.how)}\"")
            if (FlowWords.isDotted(arrow.how)) add("style=dotted")
        }
        val ending = if (attributes.isEmpty()) "" else " [${attributes.joinToString(", ")}]"
        return "${arrow.from} -> ${arrow.to}$ending;"
    }
}
