package io.github.krosstack.kscope.service.map.explorer.inside.pair

import io.github.krosstack.kscope.diagram.relation.RelationTag
import io.github.krosstack.kscope.service.map.explorer.inside.InsideNode
import kotlinx.serialization.Serializable

@Serializable
public data class InsideRow(
    public val from: InsideNode,
    public val to: InsideNode,
    public val counts: List<String> = emptyList(),
    public val tags: List<RelationTag> = emptyList(),
)
