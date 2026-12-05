package io.github.krosstack.kscope.diagram.emit.flow

import io.github.krosstack.kscope.diagram.flow.Flow
import io.github.krosstack.kscope.diagram.flow.FlowStepKind
import io.github.krosstack.kscope.diagram.flow.role.Role

internal object FlowKey {
    fun chart(flow: Flow, shape: (Role) -> String = FlowShapes::key): List<String> = buildList {
        val boxes = FlowReading.boxes(flow)
        val roles = boxes.map { it.role }.toSet()
        Role.entries.filter { it in roles }.forEach { add(shape(it)) }
        addAll(lines(FlowReading.arrows(flow).map { it.how }, "arrow"))
        if (boxes.any { it.isSelected }) add("key: heavy border = selection")
        if (boxes.any { it.outside.isNotEmpty() }) {
            add("key: dashed border = leaves the project")
            add("key: plain line = outside names of this box")
        }
        if (flow.state?.boxes?.isNotEmpty() == true) add("key: blue border = state")
    }

    fun sequence(flow: Flow): List<String> = lines(flow.order.mapNotNull { it.how }, "message", "dashed")

    private fun lines(kinds: List<FlowStepKind>, noun: String, broken: String = "dotted"): List<String> = buildList {
        val solid = FlowStepKind.entries.filter { it in kinds && !FlowWords.isDotted(it) }
        val dotted = FlowStepKind.entries.filter { it in kinds && FlowWords.isDotted(it) }
        if (solid.isNotEmpty()) add("key: solid $noun = ${solid.joinToString(", ", transform = FlowWords::of)}")
        if (dotted.isNotEmpty()) add("key: $broken $noun = ${dotted.joinToString(", ", transform = FlowWords::of)}")
    }
}
