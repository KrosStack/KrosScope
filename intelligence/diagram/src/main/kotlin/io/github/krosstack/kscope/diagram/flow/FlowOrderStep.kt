package io.github.krosstack.kscope.diagram.flow

import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable

@OptIn(ExperimentalSerializationApi::class)
@Serializable
public data class FlowOrderStep(
    public val from: String,
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    public val to: String? = null,
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    public val how: FlowStepKind? = null,
    public val depth: Int,
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    public val isRepeat: Boolean = false,
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    public val outside: List<String> = emptyList(),
)
