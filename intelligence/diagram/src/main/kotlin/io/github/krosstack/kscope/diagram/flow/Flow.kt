package io.github.krosstack.kscope.diagram.flow

import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable

@OptIn(ExperimentalSerializationApi::class)
@Serializable
public data class Flow(
    public val kind: FlowKind,
    public val root: String,
    public val bands: List<FlowBand>,
    public val boxes: List<FlowBox>,
    public val arrows: List<FlowArrow>,
    public val order: List<FlowOrderStep>,
    public val counts: FlowCounts,
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    public val state: FlowState? = null,
)
