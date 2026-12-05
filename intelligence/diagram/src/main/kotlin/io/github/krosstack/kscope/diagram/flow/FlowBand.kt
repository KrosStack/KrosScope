package io.github.krosstack.kscope.diagram.flow

import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable

@OptIn(ExperimentalSerializationApi::class)
@Serializable
public data class FlowBand(
    public val key: String,
    public val label: String,
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    public val repository: String? = null,
)
