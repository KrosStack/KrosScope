package io.github.krosstack.kscope.service.map.explorer.search

import kotlinx.serialization.Serializable

/** A search group with shown hits, a remaining-hit button and any hard-limit sentence. */
@Serializable
public data class SearchGroup(
    public val title: String,
    public val hits: List<SearchHit>,
    public val more: String? = null,
    public val cut: String? = null,
)
