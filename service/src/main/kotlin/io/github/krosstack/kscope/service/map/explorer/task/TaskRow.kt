package io.github.krosstack.kscope.service.map.explorer.task

import kotlinx.serialization.Serializable

/** One selectable task file, strongest reasons first, with ranked declarations and their remaining count. */
@Serializable
public data class TaskRow(
    public val node: String,
    public val name: String,
    public val icon: String,
    public val reasons: List<String> = emptyList(),
    public val declarations: List<TaskDeclaration> = emptyList(),
    public val moreDeclarations: String? = null,
)
