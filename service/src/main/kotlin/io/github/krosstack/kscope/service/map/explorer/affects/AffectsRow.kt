package io.github.krosstack.kscope.service.map.explorer.affects

import io.github.krosstack.kscope.diagram.relation.RelationTag
import kotlinx.serialization.Serializable

/**
 * One selectable affected file, with server-worded distance, declaration counts and uncertainty. [steps] is absent
 * for a covering test the engine did not reach through the selection's relationships.
 */
@Serializable
public data class AffectsRow(
    public val node: String,
    public val name: String,
    public val icon: String,
    public val steps: String? = null,
    public val counts: List<String> = emptyList(),
    public val tags: List<RelationTag> = emptyList(),
)
