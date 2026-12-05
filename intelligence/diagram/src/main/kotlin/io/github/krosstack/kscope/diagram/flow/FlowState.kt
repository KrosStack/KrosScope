package io.github.krosstack.kscope.diagram.flow

import kotlinx.serialization.Serializable

@Serializable
public data class FlowState(public val boxes: List<FlowBox>, public val arrows: List<FlowArrow>)
