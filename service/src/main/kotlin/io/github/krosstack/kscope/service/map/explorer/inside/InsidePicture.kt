package io.github.krosstack.kscope.service.map.explorer.inside

import io.github.krosstack.kscope.service.map.explorer.ExplorerIndex
import io.github.krosstack.kscope.service.map.explorer.link.moreRows
import io.github.krosstack.kscope.service.map.explorer.link.shownRows

internal class InsidePicture(private val index: ExplorerIndex, private val boxes: InsideBoxes) {
    fun answer(limit: InsideLimit): ExplorerInside {
        val pairs = InsidePairs(index, boxes).collect()
        val (tests, plain) = pairs.partition { it.facts.isOnlyFromTests && !index.subjects.isTestOnly(it.from) }
        val visibility = InsideVisibility(boxes.boxes, plain, limit)
        val shown = visibility.shown.toSet()
        val layout = InsideLayout(index, visibility.shown, plain.filter { it.from in shown && it.to in shown })
        val arrows = arrows(layout, plain, tests)
        val others = boxes.others.shownRows(limit)
        return ExplorerInside(
            node = boxes.holder.id,
            mode = boxes.mode,
            declarable = boxes.declarable,
            boxes = layout.boxes,
            parts = layout.parts,
            loose = visibility.loose.map(layout::loose),
            others = others.map { it.insideNode() },
            looseTitle = "not connected".takeIf { visibility.loose.isNotEmpty() },
            othersTitle = "also here".takeIf { others.isNotEmpty() },
            othersMore = moreRows(boxes.others.size - others.size),
            arrows = arrows,
            chips = insideChips(
                all = visibility.all,
                tests = arrows.count { it.set == InsideCodes.TEST },
                shortcuts = arrows.count { it.set == InsideCodes.SHORTCUT },
            ),
        )
    }

    private fun arrows(layout: InsideLayout, plain: List<InsidePair>, tests: List<InsidePair>): List<InsideArrow> {
        val arrows = InsideArrows(boxes, layout)
        val positions = layout.boxes.mapIndexed { position, box -> box.node to position }.toMap()
        return (plain.map { it to InsideCodes.PLAIN } + tests.map { it to InsideCodes.TEST })
            .filter { (pair, _) -> pair.from.id in positions && pair.to.id in positions }
            .map { (pair, set) -> arrows.arrow(pair, set) }
            .sortedWith(compareBy({ positions.getValue(it.from) }, { positions.getValue(it.to) }))
    }
}
