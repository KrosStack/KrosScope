package io.github.krosstack.kscope.service.map.explorer.search

import io.github.krosstack.kscope.service.map.WorkspaceMap
import io.github.krosstack.kscope.service.map.explorer.link.RowLimit
import kotlinx.serialization.Serializable

/** Search groups in display order, preceded by [task] when the text describes a task. */
@Serializable
public data class ExplorerSearch(
    public val groups: List<SearchGroup> = emptyList(),
    public val task: TaskSearch? = null,
)

/** The explorer's name matches and, for several words, the action to find task files. */
public fun WorkspaceMap.explorerSearch(text: String, limit: RowLimit = RowLimit.FIRST): ExplorerSearch =
    ExplorerSearchBuilder(explorer).build(text, limit)
