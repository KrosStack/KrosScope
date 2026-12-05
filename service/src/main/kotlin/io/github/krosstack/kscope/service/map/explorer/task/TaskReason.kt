package io.github.krosstack.kscope.service.map.explorer.task

import kotlinx.serialization.Serializable

/** A task ranking reason and the sentence explaining what the index measured. */
@Serializable
public data class TaskReason(public val reason: String, public val meaning: String)
