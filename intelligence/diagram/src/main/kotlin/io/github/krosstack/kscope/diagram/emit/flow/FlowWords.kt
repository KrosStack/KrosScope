package io.github.krosstack.kscope.diagram.emit.flow

import io.github.krosstack.kscope.diagram.flow.FlowStepKind

public object FlowWords {
    private val words = mapOf(
        FlowStepKind.CALLS to "calls",
        FlowStepKind.PASSES to "passes on",
        FlowStepKind.IMPLEMENTED to "implemented by",
        FlowStepKind.NATIVE to "implemented natively by",
        FlowStepKind.SERVES to "served by",
        FlowStepKind.LOADS to "loads",
        FlowStepKind.GENERATES to "generates",
        FlowStepKind.FROM to "generated from",
        FlowStepKind.READS to "reads",
        FlowStepKind.QUERIES to "queries",
    )
    private val dotted = setOf(FlowStepKind.PASSES, FlowStepKind.IMPLEMENTED, FlowStepKind.READS)

    public fun of(kind: FlowStepKind): String = words.getValue(kind)

    public fun isDotted(kind: FlowStepKind): Boolean = kind in dotted
}
