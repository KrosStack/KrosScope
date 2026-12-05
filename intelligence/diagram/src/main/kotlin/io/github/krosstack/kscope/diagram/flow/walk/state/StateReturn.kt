package io.github.krosstack.kscope.diagram.flow.walk.state

import io.github.krosstack.kscope.diagram.flow.FlowRequest
import io.github.krosstack.kscope.diagram.flow.read.targetSymbol
import io.github.krosstack.kscope.diagram.flow.walk.DeclarationWalk
import io.github.krosstack.kscope.diagram.flow.walk.FlowPlaces
import io.github.krosstack.kscope.diagram.flow.walk.FlowReader
import io.github.krosstack.kscope.diagram.flow.walk.StepReader
import io.github.krosstack.kscope.diagram.flow.walk.WalkGraph
import io.github.krosstack.kscope.diagram.flow.walk.relationshipOrder
import io.github.krosstack.kscope.model.NodeRef
import io.github.krosstack.kscope.model.RelationKind
import io.github.krosstack.kscope.model.SymbolCategory

private const val STATE_BOXES = 10

internal class StateReturn(
    private val reader: FlowReader,
    private val places: FlowPlaces,
    private val steps: StepReader,
) {
    fun read(main: WalkGraph): StateAddition {
        val through = main.boxes.filter { !it.box.isSelected && it.distance != null }
            .map { StatePaths.home(it) }.toSet()
        val collection = StateCollection(main)
        candidates(main).groupBy { it.property }.values.forEach { collection.collect(search(it, through)) }
        return collection.addition()
    }

    private fun search(candidates: List<StateCandidate>, through: Set<NodeRef>): StateSearch {
        val property = reader.flowSymbol(candidates.first().property)
        val own = if (!reader.exhausted && property?.kind?.category == SymbolCategory.VARIABLE) {
            val request = FlowRequest(property.id.value, boxes = STATE_BOXES, starters = 0)
            DeclarationWalk(reader, steps, places, request).walkState(property)
        } else {
            null
        }
        val keep = own?.let { StatePaths(it).keep(through) }.orEmpty()
        return when {
            reader.exhausted -> StateSearch.Unsearched
            own == null || keep.isEmpty() -> StateSearch.Unrelated
            else -> StateSearch.Related(candidates, own, keep)
        }
    }

    private fun candidates(main: WalkGraph): List<StateCandidate> {
        val byKey = main.boxes.associateBy { it.box.key }
        return main.starters.map { byKey.getValue(it) }.flatMap { starter ->
            starter.sourceDeclarations.sortedBy { it.value }.flatMap { reader.outgoing(NodeRef.OfSymbol(it)) }
                .sortedWith(relationshipOrder)
                .filter { it.kind == RelationKind.REFERENCES && it.subKind == "read" }
                .mapNotNull { it.targetSymbol() }.map { StateCandidate(starter.box.key, it) }
        }.distinct()
    }
}
