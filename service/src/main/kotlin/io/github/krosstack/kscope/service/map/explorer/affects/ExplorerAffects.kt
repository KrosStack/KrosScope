package io.github.krosstack.kscope.service.map.explorer.affects

import io.github.krosstack.kscope.service.KrosScope
import io.github.krosstack.kscope.service.map.WorkspaceMap
import io.github.krosstack.kscope.service.map.explorer.link.RowLimit
import kotlinx.serialization.Serializable

/** A selection's affected files and covering tests, grouped and worded for the explorer. */
@Serializable
public data class ExplorerAffects(
    public val subject: String,
    public val groups: List<AffectsGroup> = emptyList(),
    public val tests: List<AffectsGroup> = emptyList(),
    public val cut: String? = null,
    public val finding: String? = null,
)

/**
 * What changing this selection affects. Returns null for an unsupported selection or one the index cannot resolve.
 * Runs the impact engine on the caller's thread.
 */
public fun KrosScope.explorerAffects(
    map: WorkspaceMap,
    node: String,
    symbol: String? = null,
    limit: RowLimit = RowLimit.FIRST,
): ExplorerAffects? {
    val selection = AffectsSelection.of(map.explorer, node, symbol) ?: return null
    return AffectsAnswer(map.explorer, selection).of(impact(selection.text), limit)
}
