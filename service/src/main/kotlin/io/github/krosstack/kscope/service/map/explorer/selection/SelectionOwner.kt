package io.github.krosstack.kscope.service.map.explorer.selection

import kotlinx.serialization.Serializable

@Serializable
public data class SelectionOwner(public val node: String, public val symbol: String, public val label: String)
