package io.github.krosstack.kscope.diagram.flow

import kotlinx.serialization.Serializable

@Serializable
public data class FlowArrow(public val from: String, public val to: String, public val how: FlowStepKind)
