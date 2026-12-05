package io.github.krosstack.kscope.service.map.explorer.key

import io.github.krosstack.kscope.diagram.emit.flow.FlowWords
import io.github.krosstack.kscope.diagram.flow.FlowStepKind

internal fun flowArrows(): List<ExplorerMark> = FlowStepKind.entries.map { kind ->
    ExplorerMark(kind.name.lowercase(), FlowWords.of(kind), arrowSentences.getValue(kind))
}

internal fun flowMarks(): List<ExplorerMark> = listOf(
    ExplorerMark("selected", "Selection", "The declaration you selected."),
    ExplorerMark("starter", "Starter", "It calls the selection: a place where the flow starts."),
    ExplorerMark("passed-on", "Passed on", "It is handed over as a callback and runs later."),
    ExplorerMark("state", "State", "State that the flow changes and that is read back where the flow started."),
)

internal fun flowOutside(): List<ExplorerMark> = listOf(
    ExplorerMark(
        "outside",
        "Leaves the project",
        "Calls to libraries or the platform; the index does not follow them.",
    ),
)

private val arrowSentences = mapOf(
    FlowStepKind.CALLS to "The start calls the end.",
    FlowStepKind.PASSES to "The start hands the end over as a callback; it runs later.",
    FlowStepKind.IMPLEMENTED to "The call goes to an interface; the end is an implementation of it.",
    FlowStepKind.READS to "The start reads the value of the property at the end.",
    FlowStepKind.QUERIES to "The start runs the database query at the end.",
    FlowStepKind.NATIVE to "The start is declared in Kotlin or Java; the native function at the end implements it.",
    FlowStepKind.SERVES to "The start sends a request; the route at the end answers it.",
    FlowStepKind.LOADS to "The start loads the native library at the end.",
    FlowStepKind.GENERATES to "The code at the end is generated from the start.",
    FlowStepKind.FROM to "The start is generated code; the end is what it was generated from.",
)
