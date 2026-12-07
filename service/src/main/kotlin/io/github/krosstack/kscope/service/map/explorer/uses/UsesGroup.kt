package io.github.krosstack.kscope.service.map.explorer.uses

import kotlinx.serialization.Serializable

/** The shown peer rows of one module or library group and any remaining-row button. */
@Serializable
public data class UsesGroup(
    public val rows: List<UsesRow>,
    public val module: String? = null,
    public val repository: String? = null,
    public val more: String? = null,
)
