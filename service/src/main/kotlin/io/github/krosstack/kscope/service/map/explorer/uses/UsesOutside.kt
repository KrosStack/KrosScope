package io.github.krosstack.kscope.service.map.explorer.uses

import kotlinx.serialization.Serializable

/** The fold button for uses the project could not follow, with counts for each written name. */
@Serializable
public data class UsesOutside(public val label: String, public val names: List<OutsideName>)
