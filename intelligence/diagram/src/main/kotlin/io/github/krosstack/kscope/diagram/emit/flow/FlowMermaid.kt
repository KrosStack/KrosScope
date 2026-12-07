package io.github.krosstack.kscope.diagram.emit.flow

import io.github.krosstack.kscope.diagram.emit.mermaidEscape
import io.github.krosstack.kscope.diagram.flow.Flow
import io.github.krosstack.kscope.diagram.flow.FlowArrow
import io.github.krosstack.kscope.diagram.flow.FlowBox
import io.github.krosstack.kscope.diagram.flow.FlowStepKind
import kotlinx.serialization.json.JsonPrimitive

public object FlowMermaid {
    public fun render(flow: Flow): String = buildString {
        append("---\ntitle: ${JsonPrimitive(FlowReading.title(flow))}\n---\n")
        appendLine("flowchart TB")
        appendBands(flow)
        FlowReading.arrows(flow).forEach { appendLine("  ${arrow(it)}") }
        appendClasses(flow)
        (FlowKey.chart(flow) + FlowReading.counts(flow)).forEach { appendLine("%% ${it.mermaidEscape()}") }
    }

    private fun StringBuilder.appendBands(flow: Flow) {
        val stateKeys = flow.state?.boxes.orEmpty().map { it.key }.toSet()
        flow.bands.forEachIndexed { index, band ->
            appendLine("  subgraph band_$index[\"${FlowReading.band(band).mermaidEscape()}\"]")
            FlowReading.boxes(flow).filter { it.band == index }.sortedBy { it.row }.forEach { box ->
                appendLine("    ${box.key}${FlowShapes.mermaid(box.role, label(box))}${classes(box, stateKeys)}")
                appendOutside(box)
            }
            appendLine("  end")
        }
    }

    private fun label(box: FlowBox): String = buildList {
        box.home?.let { add(it.mermaidEscape()) }
        add(FlowReading.name(box).mermaidEscape())
        FlowReading.more(box)?.let { add(it.mermaidEscape()) }
    }.joinToString("<br/>")

    private fun classes(box: FlowBox, stateKeys: Set<String>): String = buildList {
        if (box.isSelected) add("selected")
        if (box.key in stateKeys) add("state")
    }.joinToString(",").let { if (it.isEmpty()) "" else ":::$it" }

    private fun StringBuilder.appendOutside(box: FlowBox) {
        if (box.outside.isEmpty()) return
        val label = FlowReading.outside(box.outside).mermaidEscape()
        appendLine("    ${box.key}_outside[\"$label\"]:::outside")
        appendLine("    ${box.key} --- ${box.key}_outside")
    }

    private fun arrow(arrow: FlowArrow): String {
        val word = FlowWords.of(arrow.how)
        val line = when {
            arrow.how == FlowStepKind.CALLS -> "-->"
            FlowWords.isDotted(arrow.how) -> "-. $word .->"
            else -> "-->|$word|"
        }
        return "${arrow.from} $line ${arrow.to}"
    }

    private fun StringBuilder.appendClasses(flow: Flow) {
        val boxes = FlowReading.boxes(flow)
        if (boxes.any { it.isSelected }) appendLine("classDef selected stroke-width:3px")
        if (boxes.any { it.outside.isNotEmpty() }) appendLine("classDef outside stroke-dasharray:5 5")
        if (flow.state?.boxes?.isNotEmpty() == true) appendLine("classDef state stroke:blue")
    }
}
