package io.github.krosstack.kscope.service.map.explorer.hierarchy

import kotlinx.serialization.Serializable

/** One side of a type family with its relationship wording and any remaining-row button. */
@Serializable
public data class HierarchyLevel(
    public val boxes: List<HierarchyBox>,
    public val word: String? = null,
    public val more: String? = null,
)
