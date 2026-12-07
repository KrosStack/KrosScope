package io.github.krosstack.kscope.service.map.explorer.inside.pair

import io.github.krosstack.kscope.service.map.explorer.ExplorerIndex
import io.github.krosstack.kscope.service.map.explorer.inside.InsideBoxes
import io.github.krosstack.kscope.service.map.explorer.inside.InsideLimit
import io.github.krosstack.kscope.service.map.explorer.inside.InsideNode
import io.github.krosstack.kscope.service.map.explorer.inside.InsidePair
import io.github.krosstack.kscope.service.map.explorer.inside.insideLabel
import io.github.krosstack.kscope.service.map.explorer.link.ExplorerRelations
import io.github.krosstack.kscope.service.map.explorer.link.moreRows
import io.github.krosstack.kscope.service.map.explorer.link.relationContext
import io.github.krosstack.kscope.service.map.explorer.link.shownRows
import io.github.krosstack.kscope.service.map.explorer.tree.ExplorerBranch

internal class InsidePairRows(
    private val index: ExplorerIndex,
    private val boxes: InsideBoxes,
    private val pair: InsidePair,
) {
    private val relations = ExplorerRelations(index)
    private val places = index.places

    fun answer(limit: InsideLimit): ExplorerInsidePair {
        val rows = collect().sortedWith(
            compareByDescending<InsidePair> { it.facts.uses }
                .thenBy { name(it.from) }.thenBy { name(it.to) }.thenBy { it.from.id }.thenBy { it.to.id },
        )
        val shown = rows.shownRows(limit)
        val short = pair.facts.short(relationContext(canBeDeclared = boxes.declarable))
        return ExplorerInsidePair(
            from = pair.from.id,
            to = pair.to.id,
            counts = short.counts,
            tags = short.tags,
            rows = shown.map(::row),
            more = moreRows(rows.size - shown.size),
        )
    }

    private fun collect(): List<InsidePair> {
        val parts = InsideRowParts(pair)
        val edges = index.data.edges
        val rows = linkedMapOf<Pair<ExplorerBranch, ExplorerBranch>, MutableList<Int>>()
        pair.positions.forEach { position ->
            val from = parts.part(pair.from, index.tree.placements[edges.fromNodes[position]])
            val to = parts.part(pair.to, index.tree.placements[edges.toNodes[position]])
            rows.getOrPut(from to to) { mutableListOf() }.add(position)
        }
        return rows.map { (ends, positions) ->
            InsidePair(ends.first, ends.second, positions, relations.facts(positions))
        }
    }

    private fun row(pair: InsidePair): InsideRow {
        val canBeDeclared = boxes.declarable && pair.from.kind != "file" && pair.to.kind != "file"
        val short = pair.facts.short(relationContext(canBeDeclared = canBeDeclared))
        return InsideRow(node(pair.from), node(pair.to), short.counts, short.tags)
    }

    private fun node(branch: ExplorerBranch): InsideNode =
        InsideNode(branch.id, branch.kind, name(branch), icon = branch.kind)

    private fun name(branch: ExplorerBranch): String = branch.insideLabel(places.moduleName(branch))
}
