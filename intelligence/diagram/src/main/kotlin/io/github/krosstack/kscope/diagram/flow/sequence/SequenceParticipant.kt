package io.github.krosstack.kscope.diagram.flow.sequence

import io.github.krosstack.kscope.diagram.flow.FlowHomeKind
import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable

/**
 * One lifeline: its [key], its [label] (qualified when two share a name), the index of its [band], and the stable
 * [homeKey] and [homeKind] of the home it stands for.
 */
@OptIn(ExperimentalSerializationApi::class)
@Serializable
public data class SequenceParticipant(
    public val key: String,
    public val label: String,
    public val band: Int,
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    public val homeKey: String? = null,
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    public val homeKind: FlowHomeKind? = null,
)
