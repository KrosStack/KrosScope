package io.github.krosstack.kscope.diagram.build

import io.github.krosstack.kscope.diagram.DiagramEdge
import io.github.krosstack.kscope.diagram.DiagramKind
import io.github.krosstack.kscope.diagram.DiagramRequest
import io.github.krosstack.kscope.diagram.DrawnState
import io.github.krosstack.kscope.diagram.Omission
import io.github.krosstack.kscope.diagram.ReasonNode
import io.github.krosstack.kscope.diagram.dependency.ModuleDependencyKind
import io.github.krosstack.kscope.diagram.dependency.moduleDependencyKind
import io.github.krosstack.kscope.diagram.relation.LinkWords
import io.github.krosstack.kscope.model.RelationKind
import io.github.krosstack.kscope.model.Relationship
import io.github.krosstack.kscope.model.Resolution
import io.github.krosstack.kscope.spi.graph.GraphReader
import io.github.krosstack.kscope.spi.graph.RelationshipQuery

internal class DiagramQuery(reader: GraphReader, val index: StructureIndex) {
    private val kinds = if (index.kind == DiagramKind.COMPONENTS) {
        setOf(RelationKind.DEPENDS_ON, RelationKind.BINDS)
    } else {
        setOf(RelationKind.DEPENDS_ON)
    }
    private val facts = reader.relationships(RelationshipQuery(kinds = kinds, limit = Int.MAX_VALUE))
        .filter { it.kind in kinds }
    private val sourceSets = index.structure.sourceSets.associateBy { it.id }
    private val reasonIds = facts.mapNotNull { reason(it.resolution) }.distinct().sorted()
        .mapIndexed { position, code -> code to "r${position + 1}" }.toMap()
    val reasonNodeIds = reasonIds.values.toSet()
    private val ends = facts.map { it to endpoints(it) }
    val edges = StructureEdges.merge(facts.mapNotNull(::project), index.kind)
    val reasons = reasonIds.map { (code, id) -> ReasonNode(id, code, 0) }

    fun omission(request: DiagramRequest, scope: Set<String>): Omission {
        val scoped = ends.filter { (_, pair) ->
            request.node == null || pair.first in scope || pair.second in scope
        }
        return Omission(
            nodes = 0,
            linksByState = emptyMap(),
            withoutNode = scoped.count { (_, pair) -> pair.first == null || pair.second == null },
            withinNode = scoped.count { (_, pair) -> pair.first != null && pair.first == pair.second },
            unresolved = if (request.withUnresolved) {
                0
            } else {
                scoped.count { (fact, pair) ->
                    fact.resolution !is Resolution.Resolved && pair.first != null
                }
            },
        )
    }

    private fun project(fact: Relationship): DiagramEdge? {
        val (from, to) = endpoints(fact)
        if (from == null || to == null || from == to) return null
        val state = when (val resolution = fact.resolution) {
            is Resolution.Resolved -> DrawnState.valueOf(resolution.certainty.name)
            is Resolution.Unresolved -> DrawnState.UNRESOLVED
            is Resolution.NotAnalysed -> DrawnState.NOT_ANALYSED
        }
        return DiagramEdge(
            from = from,
            to = to,
            label = listOfNotNull(fact.kind.name.lowercase(), fact.subKind).joinToString(":"),
            weakest = state,
            byState = mapOf(state to 1),
            byEvidence = mapOf(fact.evidenceClass.name to 1),
            isTest = index.kind == DiagramKind.MODULES &&
                moduleDependencyKind(fact, sourceSets[fact.scope.sourceSet]) == ModuleDependencyKind.TEST,
            words = if (index.kind == DiagramKind.COMPONENTS) LinkWords.outgoing(fact.kind, fact.subKind) else null,
        )
    }

    private fun endpoints(fact: Relationship): Pair<String?, String?> {
        val to = when (val resolution = fact.resolution) {
            is Resolution.Resolved -> index.ids[index.owner(resolution.target)]
            is Resolution.Unresolved, is Resolution.NotAnalysed -> reasonIds[reason(resolution)]
        }
        return index.ids[index.owner(fact.from)] to to
    }

    private fun reason(resolution: Resolution): String? = when (resolution) {
        is Resolution.Resolved -> null
        is Resolution.Unresolved -> resolution.reason.value
        is Resolution.NotAnalysed -> resolution.reason.value
    }
}
