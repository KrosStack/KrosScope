package io.github.krosstack.kscope.diagram.flow

import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable

@OptIn(ExperimentalSerializationApi::class)
@Serializable
public data class FlowCounts(
    public val boxes: Int,
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    public val testStarters: Int = 0,
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    public val moreStarters: Int = 0,
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    public val stateProperties: Int = 0,
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    public val stateNotDrawn: Int = 0,
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    public val stateNotSearched: Int = 0,
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    public val membersWalked: Int = 0,
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    public val members: Int = 0,
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    public val isCutByReadLimit: Boolean = false,
)
