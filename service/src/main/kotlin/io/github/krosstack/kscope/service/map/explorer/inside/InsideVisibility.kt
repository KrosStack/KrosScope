package io.github.krosstack.kscope.service.map.explorer.inside

import io.github.krosstack.kscope.service.map.explorer.link.shownRows
import io.github.krosstack.kscope.service.map.explorer.tree.ExplorerBranch

internal class InsideVisibility(boxes: List<ExplorerBranch>, plain: List<InsidePair>, limit: InsideLimit) {
    private val degrees = plain.flatMap { listOf(it.from, it.to) }.groupingBy { it }.eachCount()
    private val connected = boxes.filter { it in degrees }.sortedWith(
        compareByDescending<ExplorerBranch> { degrees.getValue(it) }
            .thenBy(String.CASE_INSENSITIVE_ORDER) { it.insideLabel() }.thenBy { it.id },
    )
    val shown: List<ExplorerBranch> = connected.shownRows(limit, MOST_BOXES)
    val loose: List<ExplorerBranch> = boxes.filter { it !in degrees }
    val all: Int = boxes.size.takeIf {
        connected.shownRows(InsideLimit.FIRST, MOST_BOXES).size < connected.size
    } ?: 0

    private companion object {
        const val MOST_BOXES = 12
    }
}
