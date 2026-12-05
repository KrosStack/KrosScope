package io.github.krosstack.kscope.service.map.explorer.link

import io.github.krosstack.kscope.diagram.relation.RelationFacts
import io.github.krosstack.kscope.diagram.relation.SummedLink
import io.github.krosstack.kscope.diagram.relation.relationOf
import io.github.krosstack.kscope.model.RelationKind
import io.github.krosstack.kscope.service.map.explorer.ExplorerIndex

internal class ExplorerRelations(private val index: ExplorerIndex) {
    private val provenance = LinkProvenance(index)

    fun facts(positions: List<Int>): RelationFacts =
        relationOf(positions.map { provenance.fromUsingEnd(index.data.edges.relationships[it]) })

    companion object {
        private val shownKinds = RelationKind.entries.filterTo(mutableSetOf()) { kind ->
            val facts = relationOf(listOf(SummedLink(kind)))
            facts.isDeclared || facts.uses + facts.other > 0
        }

        fun isShown(kind: RelationKind): Boolean = kind in shownKinds
    }
}
