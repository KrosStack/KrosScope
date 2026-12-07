package io.github.krosstack.kscope.diagram.layers

/** Placement and reducible arrows for a cleaned graph; lookup indexes are built once at construction. */
public data class Layering(
    /** Every node occurs once, ordered by top and then the first member's name and key. */
    public val parts: List<LayerPart>,
    /** Internal edges whose targets stand above their sources. */
    public val back: Set<LayerEdge>,
    /** Edges between parts already connected through at least one other part. */
    public val shortcuts: Set<LayerEdge>,
) {
    private val partsByKey: Map<String, LayerPart> = buildMap {
        for (part in parts) {
            for (key in part.members) put(key, part)
        }
    }
    private val layersByKey: Map<String, Int> = buildMap {
        for (part in parts) {
            part.members.forEachIndexed { position, key -> put(key, part.top + position) }
        }
    }

    /** Returns the occupied layer, or null when [key] is absent from the graph. */
    public fun layerOf(key: String): Int? = layersByKey[key]

    /** Returns the containing part, or null when [key] is absent from the graph. */
    public fun partOf(key: String): LayerPart? = partsByKey[key]

    /** Checks membership in one part of at least two members, without requiring the edge to exist. */
    public fun isInCycle(edge: LayerEdge): Boolean {
        val part = partsByKey[edge.from]
        return part != null && part.members.size > 1 && part === partsByKey[edge.to]
    }
}
