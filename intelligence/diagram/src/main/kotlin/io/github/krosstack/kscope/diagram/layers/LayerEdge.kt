package io.github.krosstack.kscope.diagram.layers

/** [from] depends on [to]; unknown endpoints and self edges are ignored during layering. */
public data class LayerEdge(
    /** Key of the dependent box, which stands above its dependency outside a circle. */
    public val from: String,
    /** Key of the dependency, which stands below its dependent outside a circle. */
    public val to: String,
)
