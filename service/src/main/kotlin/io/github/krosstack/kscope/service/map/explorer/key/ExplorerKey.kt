package io.github.krosstack.kscope.service.map.explorer.key

import io.github.krosstack.kscope.service.map.WorkspaceMap
import kotlinx.serialization.Serializable

/** Drawing roles and the vocabulary each picture and the task page can emit. */
@Serializable
public data class ExplorerKey(
    public val roles: List<ExplorerRole>,
    public val pictures: Map<String, List<ExplorerMark>>,
)

/** Returns the explorer's drawing vocabulary, including counted thresholds and task ranking reasons. */
public fun WorkspaceMap.explorerKey(): ExplorerKey = ExplorerKeyBuilder().build()
