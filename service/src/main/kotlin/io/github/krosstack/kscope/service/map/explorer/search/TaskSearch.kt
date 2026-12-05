package io.github.krosstack.kscope.service.map.explorer.search

import io.github.krosstack.kscope.service.map.explorer.task.MAX_TASK_CHARACTERS
import kotlinx.serialization.Serializable

/** The first search action for text that describes a task, including the full trimmed query. */
@Serializable
public data class TaskSearch(public val label: String, public val q: String)

internal fun taskSearch(text: String): TaskSearch? {
    val trimmed = text.trim()
    return trimmed.takeIf { it.length <= MAX_TASK_CHARACTERS && it.any(Char::isWhitespace) }
        ?.let { TaskSearch("Find the files for this task", it) }
}
