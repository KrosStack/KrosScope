package io.github.krosstack.kscope.service.map.explorer.key

import kotlinx.serialization.Serializable

/** A code emitted by a picture, its short name, and the sentence explaining its appearance. */
@Serializable
public data class ExplorerMark(public val id: String, public val name: String, public val sentence: String)
