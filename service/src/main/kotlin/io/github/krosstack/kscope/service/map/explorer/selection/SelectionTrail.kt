package io.github.krosstack.kscope.service.map.explorer.selection

import kotlinx.serialization.Serializable

@Serializable
public data class SelectionTrail(public val node: String, public val label: String, public val symbol: String? = null)
