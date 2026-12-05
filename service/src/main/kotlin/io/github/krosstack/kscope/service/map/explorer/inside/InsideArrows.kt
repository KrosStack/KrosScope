package io.github.krosstack.kscope.service.map.explorer.inside

import io.github.krosstack.kscope.diagram.relation.RelationShort
import io.github.krosstack.kscope.service.map.explorer.link.relationContext

internal class InsideArrows(private val boxes: InsideBoxes, private val layout: InsideLayout) {
    private val testNodes = layout.boxes.filter { it.isTestOnly }.mapTo(mutableSetOf()) { it.node }

    fun arrow(pair: InsidePair, set: String): InsideArrow {
        val short = pair.facts.short(relationContext(canBeDeclared = boxes.declarable))
        return InsideArrow(
            from = pair.from.id,
            to = pair.to.id,
            set = if (set == InsideCodes.PLAIN && layout.isShortcut(pair)) InsideCodes.SHORTCUT else set,
            style = style(pair, short),
            counts = short.counts,
            tags = short.tags,
            tip = tip(pair, short),
        )
    }

    private fun style(pair: InsidePair, short: RelationShort): String = when {
        pair.facts.isOnlyFromTests || pair.from.id in testNodes -> InsideCodes.GREEN
        short.tags.any { it.tag == "undeclared" } -> InsideCodes.DASHED
        pair.facts.uses >= InsideCodes.HEAVY_FROM -> InsideCodes.HEAVY
        else -> InsideCodes.PLAIN
    }

    private fun tip(pair: InsidePair, short: RelationShort): String {
        val names = "${pair.from.insideLabel()} \u2192 ${pair.to.insideLabel()}"
        return (listOf(names) + short.counts + short.tags.map { it.tag }).joinToString(" \u00b7 ")
    }
}
