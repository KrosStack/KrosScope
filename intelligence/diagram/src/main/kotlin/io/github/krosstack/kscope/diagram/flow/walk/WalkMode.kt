package io.github.krosstack.kscope.diagram.flow.walk

import io.github.krosstack.kscope.diagram.flow.FlowStepKind

internal enum class WalkMode {
    DECLARATION,
    STATE_PROPERTY,
    ;

    val hasStarters: Boolean get() = this == DECLARATION

    val stepKinds: Set<FlowStepKind>
        get() = when (this) {
            DECLARATION -> FlowStepKind.entries.toSet() - FlowStepKind.READS
            STATE_PROPERTY -> FlowStepKind.entries.toSet()
        }
}
