package io.github.krosstack.kscope.service.map.explorer.inside

import io.github.krosstack.kscope.service.map.WorkspaceMap
import io.github.krosstack.kscope.service.map.explorer.link.ExplorerChip
import kotlinx.serialization.Serializable

/** A container picture whose shapes, switches and remaining-row labels are computed by the server. */
@Serializable
public data class ExplorerInside(
    public val node: String,
    public val mode: String,
    public val declarable: Boolean,
    public val boxes: List<InsideBox> = emptyList(),
    public val parts: List<InsidePart> = emptyList(),
    public val loose: List<InsideBox> = emptyList(),
    public val others: List<InsideNode> = emptyList(),
    public val othersMore: String? = null,
    public val arrows: List<InsideArrow> = emptyList(),
    public val chips: List<ExplorerChip> = emptyList(),
    public val looseTitle: String? = null,
    public val othersTitle: String? = null,
) {
    init {
        require(mode in InsideCodes.modes) { "Unknown Inside picture mode: $mode" }
    }
}

/** Returns the container picture for [node], or null when the snapshot has no such node. */
public fun WorkspaceMap.explorerInside(node: String, limit: InsideLimit = InsideLimit.FIRST): ExplorerInside? =
    explorer.tree.nodes[node]?.let { InsidePicture(explorer, InsideBoxes(it)).answer(limit) }
