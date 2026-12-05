package io.github.krosstack.kscope.service.map.explorer.selection

import io.github.krosstack.kscope.service.map.WorkspaceMap
import kotlinx.serialization.Serializable

/** The selected subject, complete trail, titled picture tabs and any empty-selection finding. */
@Serializable
public data class ExplorerSelection(
    public val node: String,
    public val kind: String,
    public val trail: List<SelectionTrail>,
    public val subject: SelectionSubject,
    public val tabs: List<SelectionTab>,
    public val owner: SelectionOwner? = null,
    public val members: List<SelectionMember>? = null,
    public val finding: String? = null,
)

/** Returns the selected tree node or its declaration, or null for a destination outside that node. */
public fun WorkspaceMap.explorerSelection(node: String, symbol: String? = null): ExplorerSelection? =
    ExplorerSelectionBuilder(explorer).build(node, symbol)
