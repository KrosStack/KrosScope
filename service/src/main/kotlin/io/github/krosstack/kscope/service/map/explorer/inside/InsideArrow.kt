package io.github.krosstack.kscope.service.map.explorer.inside

import io.github.krosstack.kscope.diagram.relation.RelationTag
import kotlinx.serialization.Serializable

/** A counted relation with a named visibility set, line style and complete tooltip. */
@Serializable
public data class InsideArrow(
    public val from: String,
    public val to: String,
    public val set: String,
    public val style: String,
    public val counts: List<String> = emptyList(),
    public val tags: List<RelationTag> = emptyList(),
    public val tip: String,
) {
    init {
        require(set in InsideCodes.sets) { "Unknown Inside arrow set: $set" }
        require(style in InsideCodes.styles) { "Unknown Inside arrow style: $style" }
    }
}
