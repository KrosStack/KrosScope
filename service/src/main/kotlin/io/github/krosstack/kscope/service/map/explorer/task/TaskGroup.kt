package io.github.krosstack.kscope.service.map.explorer.task

import kotlinx.serialization.Serializable

/** A module's files from the displayed head of the task ranking. */
@Serializable
public data class TaskGroup(
    public val module: String? = null,
    public val repository: String? = null,
    public val rows: List<TaskRow>,
)
