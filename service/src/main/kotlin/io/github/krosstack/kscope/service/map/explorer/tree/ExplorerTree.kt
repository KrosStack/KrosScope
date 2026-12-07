package io.github.krosstack.kscope.service.map.explorer.tree

import io.github.krosstack.kscope.service.map.WorkspaceMap
import kotlinx.serialization.Serializable

/** The tree to draw and its snapshot's read instant, serialized as an ISO-8601 UTC instant. */
@Serializable
public data class ExplorerTree(public val root: ExplorerNode, public val readAt: String)

/** The explorer tree and the UTC instant when its immutable snapshot was read from the index. */
public fun WorkspaceMap.explorerTree(): ExplorerTree =
    ExplorerTree(explorer.tree.root.view(), explorer.data.readAt.toString())
