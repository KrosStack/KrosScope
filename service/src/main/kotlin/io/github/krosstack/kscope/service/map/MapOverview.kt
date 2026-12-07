package io.github.krosstack.kscope.service.map

/** The workspace tree and the level of its index, shared by explorer answers. */
public data class MapOverview(
    public val workspace: String,
    public val level: String? = null,
    public val nodes: List<MapNode>,
)
