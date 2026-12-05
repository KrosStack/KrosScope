package io.github.krosstack.kscope.diagram.layers

/** Describes parts of mutually dependent boxes (or single boxes outside circles) and the layer of each box. */
public object Layers {
    /**
     * Returns the parts and layers, back edges pointing upward within a part, and shortcuts covered by other paths
     * between parts. Ignores self edges and edges with unknown endpoints, counts equal edges once, and rejects
     * duplicate node keys with an [IllegalArgumentException] naming the key.
     */
    public fun of(nodes: Collection<LayerNode>, edges: Collection<LayerEdge>): Layering {
        val graph = LayerGraph(nodes, edges)
        val parts = PartGraph(graph, StrongParts.of(graph))
        val tops = PartTops.of(parts)
        val ordered = PartOrder.of(graph, parts, tops)
        return Layering(ordered, PartOrder.backEdges(graph, parts, ordered), PartReach.shortcuts(graph, parts))
    }
}
