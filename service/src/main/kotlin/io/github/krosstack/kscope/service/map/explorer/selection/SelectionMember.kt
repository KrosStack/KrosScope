package io.github.krosstack.kscope.service.map.explorer.selection

import io.github.krosstack.kscope.diagram.flow.role.Role
import kotlinx.serialization.Serializable

@Serializable
public data class SelectionMember(
    public val node: String,
    public val symbol: String,
    public val name: String,
    public val role: Role,
    public val proof: String,
    public val depth: Int,
    public val rest: String? = null,
    public val line: Int? = null,
)
