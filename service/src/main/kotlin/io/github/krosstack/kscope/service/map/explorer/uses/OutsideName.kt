package io.github.krosstack.kscope.service.map.explorer.uses

import kotlinx.serialization.Serializable

/** A written target name and its number of uses in display words. */
@Serializable
public data class OutsideName(public val name: String, public val count: String)
