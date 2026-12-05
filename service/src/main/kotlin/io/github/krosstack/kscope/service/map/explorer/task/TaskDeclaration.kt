package io.github.krosstack.kscope.service.map.explorer.task

import io.github.krosstack.kscope.diagram.flow.role.Role
import kotlinx.serialization.Serializable

/** A ranked declaration and the file and symbol identities accepted by selection. */
@Serializable
public data class TaskDeclaration(
    public val node: String,
    public val symbol: String,
    public val name: String,
    public val role: Role,
)
