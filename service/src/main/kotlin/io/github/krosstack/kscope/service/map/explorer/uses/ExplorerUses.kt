package io.github.krosstack.kscope.service.map.explorer.uses

import io.github.krosstack.kscope.service.map.WorkspaceMap
import io.github.krosstack.kscope.service.map.explorer.link.RowLimit
import kotlinx.serialization.Serializable

/** Both directions of use, with independently folded groups and counted test switches. */
@Serializable
public data class ExplorerUses(public val usedBy: UsesSide, public val uses: UsesSide)

/** Returns both use lists with independently folded groups, or every row for [RowLimit.ALL]. */
public fun WorkspaceMap.explorerUses(
    node: String,
    symbol: String? = null,
    limit: RowLimit = RowLimit.FIRST,
): ExplorerUses? = UsesSelection(explorer).answer(node, symbol, limit)
