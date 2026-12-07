package io.github.krosstack.kscope.service.map.explorer.selection

import kotlinx.serialization.Serializable

/** A selectable picture and the title the page prints for it. */
@Serializable
public data class SelectionTab(public val id: String, public val title: String)
