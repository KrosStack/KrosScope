package io.github.krosstack.kscope.service.map

import io.github.krosstack.kscope.service.map.edges.EdgeTable
import io.github.krosstack.kscope.service.map.explorer.ExplorerIndex
import io.github.krosstack.kscope.service.map.tree.NodeIndex
import io.github.krosstack.kscope.service.map.tree.SymbolNodes
import io.github.krosstack.kscope.service.map.tree.TreeIndex
import java.time.Clock

/**
 * The tree of a workspace with indexed declarations and relationships. It holds copied
 * data only, no reference to the store or to the workspace, and it never changes, so any thread can read it.
 */
public class WorkspaceMap internal constructor(public val overview: MapOverview, private val data: MapData) {
    internal val explorer: ExplorerIndex by lazy { ExplorerIndex(overview, data) }

    internal fun positionOf(nodeId: String): Int? = data.nodeIds[nodeId]

    public companion object {
        /** The map of a workspace that has no index: it has no nodes. */
        public fun empty(workspace: String, clock: Clock = Clock.systemUTC()): WorkspaceMap {
            val overview = MapOverview(workspace = workspace, nodes = emptyList())
            return WorkspaceMap(overview, emptyData(clock))
        }

        private fun emptyData(clock: Clock): MapData {
            val edges = EdgeTable(emptyList(), IntArray(0), IntArray(0))
            val tree = TreeIndex(emptyMap(), emptyMap(), emptyMap(), emptyMap())
            val index = NodeIndex(tree, SymbolNodes(emptyMap(), IntArray(0)))
            return MapData(
                emptyMap(),
                index,
                emptyList(),
                edges,
                readAt = clock.instant(),
            )
        }
    }
}
