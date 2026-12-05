package io.github.krosstack.kscope.service.map.explorer.inside

import io.github.krosstack.kscope.model.RelationKind
import io.github.krosstack.kscope.service.map.explorer.ExplorerIndex
import io.github.krosstack.kscope.service.map.explorer.link.ExplorerRelations
import io.github.krosstack.kscope.service.map.explorer.link.TreeLinks
import io.github.krosstack.kscope.service.map.explorer.tree.ExplorerBranch

internal class InsidePairs(private val index: ExplorerIndex, private val boxes: InsideBoxes) {
    private val relations = ExplorerRelations(index)
    private val owners = arrayOfNulls<ExplorerBranch>(index.tree.root.end)

    init {
        boxes.boxes.forEach { box ->
            for (position in box.start until box.end) owners[position] = box
        }
    }

    fun collect(): List<InsidePair> {
        val edges = index.data.edges
        val pairs = linkedMapOf<Pair<ExplorerBranch, ExplorerBranch>, MutableList<Int>>()
        TreeLinks(index).forEachLink { position, source, target ->
            val ends = endsOf(source, target)
            if (ends != null && isCounted(edges.relationships[position].kind)) {
                pairs.getOrPut(ends) { mutableListOf() }.add(position)
            }
        }
        return pairs.map { (ends, positions) ->
            InsidePair(ends.first, ends.second, positions, relations.facts(positions))
        }
    }

    private fun endsOf(source: ExplorerBranch, target: ExplorerBranch?): Pair<ExplorerBranch, ExplorerBranch>? {
        val from = owners[source.start]
        val to = target?.let { owners[it.start] }
        return if (from != null && to != null && from != to) from to to else null
    }

    private fun isCounted(kind: RelationKind): Boolean =
        ExplorerRelations.isShown(kind) && (boxes.declarable || kind != RelationKind.DEPENDS_ON)
}
