package io.github.krosstack.kscope.service.map.explorer.inside.pair

import io.github.krosstack.kscope.diagram.relation.RelationTag
import io.github.krosstack.kscope.service.map.WorkspaceMap
import io.github.krosstack.kscope.service.map.explorer.inside.InsideBoxes
import io.github.krosstack.kscope.service.map.explorer.inside.InsideLimit
import io.github.krosstack.kscope.service.map.explorer.inside.InsidePairs
import kotlinx.serialization.Serializable

/** The relation between two boxes with independently folded evidence rows. */
@Serializable
public data class ExplorerInsidePair(
    public val from: String,
    public val to: String,
    public val counts: List<String> = emptyList(),
    public val tags: List<RelationTag> = emptyList(),
    public val rows: List<InsideRow> = emptyList(),
    public val more: String? = null,
)

/** Returns the counted relation and evidence rows for two distinct boxes of the selected holder. */
public fun WorkspaceMap.explorerInsidePair(
    node: String,
    from: String,
    to: String,
    limit: InsideLimit = InsideLimit.FIRST,
): ExplorerInsidePair? {
    val selection = explorer.tree.nodes[node] ?: return null
    val boxes = InsideBoxes(selection)
    val ends = boxes.boxes.associateBy { it.id }
    return if (from in ends && to in ends && from != to) {
        InsidePairs(explorer, boxes).collect().singleOrNull { it.from.id == from && it.to.id == to }
            ?.let { InsidePairRows(explorer, boxes, it).answer(limit) }
    } else {
        null
    }
}
