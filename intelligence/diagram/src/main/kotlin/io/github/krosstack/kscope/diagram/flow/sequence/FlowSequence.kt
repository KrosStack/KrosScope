package io.github.krosstack.kscope.diagram.flow.sequence

import kotlinx.serialization.Serializable

/** A flow as a sequence: [participants] in order of first appearance, [steps] in order, then the [notes]. */
@Serializable
public data class FlowSequence(
    public val title: String,
    public val participants: List<SequenceParticipant>,
    public val steps: List<SequenceStep>,
    public val notes: List<String>,
)
