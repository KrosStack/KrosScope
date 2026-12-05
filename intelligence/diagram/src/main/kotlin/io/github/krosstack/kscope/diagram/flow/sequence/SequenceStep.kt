package io.github.krosstack.kscope.diagram.flow.sequence

import io.github.krosstack.kscope.diagram.flow.FlowStepKind
import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable

/**
 * A message from [from] to [to] with its [text] and [kind], dashed when [isDashed], leading to the flow box [box];
 * or, when [note] is set, a note beside the participant [beside].
 */
@OptIn(ExperimentalSerializationApi::class)
@Serializable
public data class SequenceStep(
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    public val from: String? = null,
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    public val to: String? = null,
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    public val text: String? = null,
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    public val kind: FlowStepKind? = null,
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    public val isDashed: Boolean = false,
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    public val box: String? = null,
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    public val note: String? = null,
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    public val beside: String? = null,
)
