package io.github.krosstack.kscope.service.map.explorer.link

import kotlinx.serialization.Serializable

/** A picture switch with its complete counted button label. */
@Serializable
public data class ExplorerChip(public val id: String, public val label: String)
