package io.github.krosstack.kscope.service.map.explorer.sequence

import io.github.krosstack.kscope.diagram.flow.role.Role
import io.github.krosstack.kscope.service.map.explorer.tree.explorerKinds
import kotlinx.serialization.Serializable

/** A sequence lifeline with its destination and a named role or file icon. */
@Serializable
public data class SequenceParticipant(
    public val key: String,
    public val label: String,
    public val band: String,
    public val node: String? = null,
    public val symbol: String? = null,
    public val icon: String? = null,
    public val role: Role? = null,
) {
    init {
        require(icon == null || icon in explorerKinds) { "Unknown explorer icon: $icon" }
        require(role != null || icon != null) { "A sequence participant needs a role or an icon." }
    }
}
