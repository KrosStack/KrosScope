package io.github.krosstack.kscope.service.map.explorer.inside

import kotlinx.serialization.Serializable

/** A positioned container box with its named icon and optional cycle membership. */
@Serializable
public data class InsideBox(
    public val node: String,
    public val kind: String,
    public val label: String,
    public val icon: String,
    public val fact: String? = null,
    public val layer: Int? = null,
    public val part: Int? = null,
    public val isTestOnly: Boolean = false,
)
