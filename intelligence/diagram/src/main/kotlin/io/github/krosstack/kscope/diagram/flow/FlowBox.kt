package io.github.krosstack.kscope.diagram.flow

import io.github.krosstack.kscope.diagram.flow.role.Role
import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable

@OptIn(ExperimentalSerializationApi::class)
@Serializable
public data class FlowBox(
    public val key: String,
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    public val symbol: String? = null,
    public val name: String,
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    public val home: String? = null,
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    public val homeKey: String? = null,
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    public val homeKind: FlowHomeKind? = null,
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    public val suffix: String? = null,
    public val role: Role,
    public val proof: String,
    public val band: Int,
    public val row: Int,
    /**
     * Distance below the walk's selection, or -1 for an entry-only starter.
     * A starter reached downstream reports its downstream distance.
     */
    public val depth: Int,
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    public val isStarter: Boolean = false,
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    public val isSelected: Boolean = false,
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    public val isPassedOn: Boolean = false,
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    public val outside: List<String> = emptyList(),
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    public val moreCalls: Int = 0,
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    public val testDoubles: Int = 0,
)
