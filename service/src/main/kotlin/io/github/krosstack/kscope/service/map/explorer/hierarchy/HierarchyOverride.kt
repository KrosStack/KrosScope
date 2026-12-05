package io.github.krosstack.kscope.service.map.explorer.hierarchy

import io.github.krosstack.kscope.diagram.flow.role.Role
import kotlinx.serialization.Serializable

@Serializable
public data class HierarchyOverride(
    public val symbol: String,
    public val node: String?,
    public val name: String,
    public val role: Role,
    public val count: String,
    public val others: List<HierarchyBox>,
)
