package io.github.krosstack.kscope.diagram.layers

/** Boxes in one strongly connected part, or a single box outside any circle. */
public data class LayerPart(
    /** Member keys in standing order: the first occupies [top], each next member one layer below. */
    public val members: List<String>,
    /** First occupied layer, with zero at the top of the picture. */
    public val top: Int,
)
