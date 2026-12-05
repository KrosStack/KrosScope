package io.github.krosstack.kscope.service.map.explorer.task

import io.github.krosstack.kscope.service.KrosScope
import io.github.krosstack.kscope.service.map.WorkspaceMap
import io.github.krosstack.kscope.service.map.explorer.link.RowLimit
import kotlinx.serialization.Serializable

/** The head of a task's ranking, grouped by module with tests apart and counts of files beyond the shown prefix. */
@Serializable
public data class ExplorerTasks(
    public val query: String,
    public val groups: List<TaskGroup> = emptyList(),
    public val tests: List<TaskGroup> = emptyList(),
    public val finding: String? = null,
    public val more: String? = null,
    public val moreTests: String? = null,
)

/**
 * Ranks files for [text] on the caller's thread. FIRST shows six production files and six tests globally, and six
 * declarations per file. Each prefix extends to seven to avoid hiding one row; ALL retains the full ranking.
 */
public fun KrosScope.explorerTasks(map: WorkspaceMap, text: String, limit: RowLimit = RowLimit.FIRST): ExplorerTasks =
    TaskAnswer(map.explorer).of(analyze(text, includeContextEstimates = false), limit)
