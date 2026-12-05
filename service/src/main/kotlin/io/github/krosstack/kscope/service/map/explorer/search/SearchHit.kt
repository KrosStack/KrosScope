package io.github.krosstack.kscope.service.map.explorer.search

import io.github.krosstack.kscope.diagram.flow.role.Role
import kotlinx.serialization.Serializable

@Serializable
public data class SearchHit(
    public val label: String,
    public val what: String,
    public val where: String? = null,
    public val node: String,
    public val role: Role? = null,
    public val icon: String? = null,
    public val symbol: String? = null,
)
