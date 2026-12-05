package io.github.krosstack.kscope.service.map.explorer.inside

import kotlinx.serialization.Serializable

@Serializable
public data class InsidePart(public val part: Int, public val members: List<String>)
