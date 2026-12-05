package io.github.krosstack.kscope.diagram.flow

import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable

@OptIn(ExperimentalSerializationApi::class)
@Serializable
public data class FlowRequest(
    public val symbol: String,
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    public val depth: Int? = null,
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    public val boxes: Int = 26,
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    public val starters: Int = 4,
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    public val withState: Boolean = false,
) {
    init {
        require(depth == null || depth >= 0) { "Depth must be nonnegative" }
        require(boxes > 0) { "At least one box is required" }
        require(starters >= 0) { "Starters must be nonnegative" }
    }
}
