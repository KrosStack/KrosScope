package io.github.krosstack.kscope.service.map.explorer.selection

import io.github.krosstack.kscope.diagram.flow.role.Role
import kotlinx.serialization.Serializable

@Serializable
public data class SelectionSubject(
    public val title: String,
    public val facts: List<String>,
    public val role: Role? = null,
    public val proof: String? = null,
    public val icon: String? = null,
    public val path: String? = null,
    public val signature: String? = null,
)
