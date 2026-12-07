package io.github.krosstack.kscope.service.map.explorer.affects

import io.github.krosstack.kscope.diagram.relation.RelationTag
import kotlinx.serialization.Serializable

/** A selectable module's reached files and any distance and uncertainty for reaching the module as a whole. */
@Serializable
public data class AffectsGroup(
    public val module: String? = null,
    public val repository: String? = null,
    public val rows: List<AffectsRow>,
    public val more: String? = null,
    public val node: String? = null,
    public val steps: String? = null,
    public val tags: List<RelationTag> = emptyList(),
)
