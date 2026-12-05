package io.github.krosstack.kscope.service.map

/**
 * One workspace tree node. [parent] is its parent's position in [MapOverview.nodes]; parents precede children.
 * [lines] and [symbols] count only this node's contents.
 */
public data class MapNode(
    public val id: String,
    public val parent: Int,
    public val type: String,
    public val label: String,
    public val lines: Int = 0,
    public val symbols: Int = 0,
    public val category: String? = null,
    public val path: String? = null,
)
