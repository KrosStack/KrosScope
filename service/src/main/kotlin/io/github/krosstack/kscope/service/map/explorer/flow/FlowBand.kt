package io.github.krosstack.kscope.service.map.explorer.flow

import kotlinx.serialization.Serializable

/** A module label with its repository name kept separate in a workspace of several repositories. */
@Serializable
public data class FlowBand(public val label: String, public val repository: String? = null)
