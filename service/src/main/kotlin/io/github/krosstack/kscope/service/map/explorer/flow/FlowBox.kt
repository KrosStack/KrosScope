package io.github.krosstack.kscope.service.map.explorer.flow

import io.github.krosstack.kscope.diagram.flow.role.Role
import kotlinx.serialization.Serializable

/** A positioned declaration box with its role, destination and complete outside names. */
@Serializable
public data class FlowBox(
    public val key: String,
    public val name: String,
    public val role: Role,
    public val band: Int,
    public val row: Int,
    public val depth: Int,
    public val node: String? = null,
    public val symbol: String? = null,
    public val home: String? = null,
    public val suffix: String? = null,
    public val isSelected: Boolean = false,
    public val isStarter: Boolean = false,
    public val isPassedOn: Boolean = false,
    public val isState: Boolean = false,
    public val more: String? = null,
    public val outside: String? = null,
    public val doubles: String? = null,
    public val outsideNames: List<String> = emptyList(),
)
