package io.github.krosstack.kscope.service.map.explorer.flow

import io.github.krosstack.kscope.diagram.flow.FlowStepKind
import kotlinx.serialization.Serializable

@Serializable
public data class FlowArrow(
    public val from: String,
    public val to: String,
    public val kind: FlowStepKind,
    public val words: String? = null,
    public val isDotted: Boolean = false,
)
