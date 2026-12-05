package io.github.krosstack.kscope.service.map.explorer.uses

import io.github.krosstack.kscope.diagram.flow.role.Role
import io.github.krosstack.kscope.diagram.relation.RelationTag
import io.github.krosstack.kscope.service.map.explorer.tree.explorerKinds
import kotlinx.serialization.Serializable

/** A use-list peer with a named role or icon, counted evidence and any selectable destination. */
@Serializable
public data class UsesRow(
    public val name: String,
    public val counts: List<String>,
    public val tags: List<RelationTag>,
    public val node: String? = null,
    public val symbol: String? = null,
    public val role: Role? = null,
    public val icon: String? = null,
) {
    init {
        require(icon == null || icon in explorerKinds) { "Unknown explorer icon: $icon" }
        require(role != null || icon != null) { "A use row needs a role or an icon." }
    }
}
