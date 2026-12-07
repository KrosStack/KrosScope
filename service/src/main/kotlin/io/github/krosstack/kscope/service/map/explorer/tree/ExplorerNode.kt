package io.github.krosstack.kscope.service.map.explorer.tree

import kotlinx.serialization.Serializable

/** A selectable tree row with its stable identity, children and named drawing icon. */
@Serializable
public data class ExplorerNode(
    public val id: String,
    public val kind: String,
    public val label: String,
    public val icon: String,
    public val tag: String? = null,
    public val children: List<ExplorerNode> = emptyList(),
)
