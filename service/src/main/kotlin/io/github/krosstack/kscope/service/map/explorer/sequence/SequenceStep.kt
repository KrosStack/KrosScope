package io.github.krosstack.kscope.service.map.explorer.sequence

import io.github.krosstack.kscope.diagram.flow.FlowStepKind
import io.github.krosstack.kscope.diagram.flow.role.Role
import io.github.krosstack.kscope.service.map.explorer.tree.explorerKinds
import kotlinx.serialization.Serializable

/** A message or outside note with its named shape and complete outside names. */
@Serializable
public data class SequenceStep(
    public val from: String? = null,
    public val to: String? = null,
    public val text: String? = null,
    public val kind: FlowStepKind? = null,
    public val isDashed: Boolean = false,
    public val node: String? = null,
    public val symbol: String? = null,
    public val note: String? = null,
    public val beside: String? = null,
    public val icon: String? = null,
    public val role: Role? = null,
    public val outsideNames: List<String> = emptyList(),
) {
    init {
        require(icon == null || icon in explorerKinds) { "Unknown explorer icon: $icon" }
        require(role != null || icon != null) { "A sequence step needs a role or an icon." }
    }
}
