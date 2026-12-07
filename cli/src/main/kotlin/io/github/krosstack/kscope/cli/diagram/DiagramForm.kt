package io.github.krosstack.kscope.cli.diagram

import io.github.krosstack.kscope.diagram.emit.flow.FlowMermaid
import io.github.krosstack.kscope.diagram.emit.flow.SequenceMermaid
import io.github.krosstack.kscope.diagram.flow.Flow

internal enum class DiagramForm {
    FLOWCHART,
    SEQUENCE,
    ;

    fun mermaid(flow: Flow): String = when (this) {
        FLOWCHART -> FlowMermaid.render(flow)
        SEQUENCE -> SequenceMermaid.render(flow)
    }
}
