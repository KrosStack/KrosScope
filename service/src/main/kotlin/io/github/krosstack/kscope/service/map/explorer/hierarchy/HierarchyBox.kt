package io.github.krosstack.kscope.service.map.explorer.hierarchy

import io.github.krosstack.kscope.diagram.flow.role.Role
import io.github.krosstack.kscope.service.map.explorer.tree.explorerKinds
import kotlinx.serialization.Serializable

/** A declaration in a type family, or an outside name marked with a library icon. */
@Serializable
public data class HierarchyBox(
    public val name: String,
    public val symbol: String? = null,
    public val node: String? = null,
    public val role: Role? = null,
    public val where: String? = null,
    public val isLikely: Boolean = false,
    public val isOutside: Boolean = false,
    public val word: String? = null,
    public val icon: String? = null,
) {
    init {
        require(icon == null || icon in explorerKinds) { "Unknown explorer icon: $icon" }
        require(role != null || icon != null) { "A hierarchy box needs a role or an icon." }
    }
}
