package io.github.krosstack.kscope.service.map.explorer.key

import io.github.krosstack.kscope.diagram.flow.role.Role
import kotlinx.serialization.Serializable

@Serializable
public data class ExplorerRole(public val role: Role, public val name: String, public val proof: String)
