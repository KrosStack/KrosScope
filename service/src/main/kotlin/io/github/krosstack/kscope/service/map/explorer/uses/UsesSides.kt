package io.github.krosstack.kscope.service.map.explorer.uses

import io.github.krosstack.kscope.diagram.relation.relationCount
import io.github.krosstack.kscope.service.map.explorer.link.ExplorerChip
import io.github.krosstack.kscope.service.map.explorer.link.LinkDirection
import io.github.krosstack.kscope.service.map.explorer.link.RowLimit
import io.github.krosstack.kscope.service.map.explorer.link.countNumber
import io.github.krosstack.kscope.service.map.explorer.link.moreRows
import io.github.krosstack.kscope.service.map.explorer.link.shownRows

internal object UsesSides {
    private val rowOrder = compareByDescending<UsesEntry> { it.weight }
        .thenBy(String.CASE_INSENSITIVE_ORDER) { it.row.name }.thenBy { it.row.symbol ?: it.row.node }
    private val groupOrder = compareBy<List<UsesEntry>> { it.first().isOutside }
        .thenByDescending { group -> group.sumOf { it.weight } }
        .thenBy(String.CASE_INSENSITIVE_ORDER) { it.first().module ?: it.first().row.name }
        .thenBy { it.first().group }

    fun side(
        entries: List<UsesEntry>,
        direction: LinkDirection,
        outside: UsesOutside? = null,
        limit: RowLimit = RowLimit.FIRST,
    ): UsesSide = UsesSide(
        heading = heading(entries.size, direction),
        groups = groups(entries.filterNot { it.isTest }, limit),
        tests = groups(entries.filter { it.isTest }, limit),
        outside = outside,
        empty = "nothing".takeIf { entries.isEmpty() && outside == null },
        testsChip = entries.count { it.isTest }.takeIf { it > 0 }?.let {
            ExplorerChip("tests", "+${relationCount(it, "test")}")
        },
    )

    private fun heading(count: Int, direction: LinkDirection): String {
        val title = when (direction) {
            LinkDirection.INCOMING -> "Used by"
            LinkDirection.OUTGOING -> "Uses"
        }
        return if (count > 0) "$title ${countNumber(count)}" else title
    }

    private fun groups(entries: List<UsesEntry>, limit: RowLimit): List<UsesGroup> = entries.groupBy { it.group }.values
        .map { it.sortedWith(rowOrder) }.sortedWith(groupOrder).map { group ->
            val shown = group.shownRows(limit)
            UsesGroup(
                rows = shown.map { it.row },
                module = group.first().module,
                repository = group.first().repository,
                more = moreRows(group.size - shown.size),
            )
        }
}

internal fun libraryUsesGroup(library: String?): String = "outside:${library.orEmpty()}"
