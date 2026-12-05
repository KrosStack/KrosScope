package io.github.krosstack.kscope.diagram.flow.walk

import io.github.krosstack.kscope.diagram.dependency.ModuleDependencies
import io.github.krosstack.kscope.diagram.flow.FlowStepKind
import io.github.krosstack.kscope.diagram.flow.read.sourceSymbol
import io.github.krosstack.kscope.diagram.flow.read.targetSymbol
import io.github.krosstack.kscope.model.NodeRef
import io.github.krosstack.kscope.model.RelationKind
import io.github.krosstack.kscope.model.Relationship
import io.github.krosstack.kscope.model.Resolution
import io.github.krosstack.kscope.model.Symbol
import io.github.krosstack.kscope.model.SymbolCategory
import io.github.krosstack.kscope.model.SymbolFlag
import io.github.krosstack.kscope.model.SymbolOrigin

internal class StepReader(private val reader: FlowReader, private val places: FlowPlaces) {
    private val testSupport by lazy { ModuleDependencies(reader).testSupportModules }

    fun read(symbol: Symbol, mode: WalkMode): DeclarationSteps? {
        val outgoing = reader.outgoing(NodeRef.OfSymbol(symbol.id)).sortedWith(relationshipOrder)
        val steps = outgoing.mapNotNull { forward(symbol, it, mode) }.toMutableList()
        val incoming = reader.incoming(NodeRef.OfSymbol(symbol.id)).sortedWith(relationshipOrder)
        steps += generatedFrom(symbol, incoming)
        val implementations = incoming.filter { it.kind == RelationKind.OVERRIDES }
            .mapNotNull { it.sourceSymbol()?.let { id -> reader.flowSymbol(id) } }
            .distinctBy { it.id }.sortedBy { it.id.value }
        val doubles = if (implementations.isEmpty()) {
            emptyList()
        } else {
            implementations.filter {
                places.module(it) in testSupport || places.isTestSource(it.id, it.scope.sourceSet) ||
                    SymbolFlag.TEST in it.flags
            }
        }
        val doubleIds = doubles.map { it.id }.toSet()
        steps += implementations.filterNot { it.id in doubleIds }.map { step(it, FlowStepKind.IMPLEMENTED) }
        val open = openCalls(outgoing)
        return if (reader.exhausted && steps.isEmpty()) {
            null
        } else {
            DeclarationSteps(
                steps.sortedBy { it.position }.distinctBy { it.target.id to it.how },
                open.mapNotNull { hint(it) }.distinct(),
                open.firstOrNull()?.let { StepPosition.at(it.site, FlowStepKind.CALLS, "") },
                doubles.size,
            )
        }
    }

    private fun forward(source: Symbol, relationship: Relationship, mode: WalkMode): FlowStep? {
        val how = relationship.stepKind() ?: readKind(source, relationship, mode) ?: return null
        val target = relationship.targetSymbol()?.let { reader.flowSymbol(it) }
        return target?.takeUnless { relationship.subKind == "constructor" }?.let {
            val site = relationship.site.takeUnless {
                relationship.kind == RelationKind.BINDS || relationship.kind == RelationKind.GENERATES
            }
            FlowStep(it, how, StepPosition.at(site, how, it.id.value))
        }
    }

    private fun readKind(source: Symbol, relationship: Relationship, mode: WalkMode): FlowStepKind? {
        val isRead = relationship.kind == RelationKind.REFERENCES && relationship.subKind == "read"
        if (FlowStepKind.READS !in mode.stepKinds || !isRead) return null
        val target = relationship.targetSymbol()?.let { reader.symbol(it) }
        return FlowStepKind.READS.takeIf {
            target != null && target.kind.category == SymbolCategory.VARIABLE &&
                flowHome(source) != flowHome(target)
        }
    }

    private fun generatedFrom(symbol: Symbol, incoming: List<Relationship>): List<FlowStep> {
        val origin = (symbol.origin as? SymbolOrigin.Generated)?.sourceOfTruth as? NodeRef.OfSymbol
        val ids = incoming.filter { it.kind == RelationKind.GENERATES }.mapNotNull { it.sourceSymbol() } +
            listOfNotNull(origin?.id)
        return ids.distinct().sortedBy { it.value }.mapNotNull { reader.flowSymbol(it) }
            .map { step(it, FlowStepKind.FROM) }
    }

    private fun step(symbol: Symbol, how: FlowStepKind): FlowStep =
        FlowStep(symbol, how, StepPosition.at(null, how, symbol.id.value))

    private fun openCalls(outgoing: List<Relationship>): List<Relationship> {
        val resolved = outgoing.filter { it.resolution is Resolution.Resolved && it.site != null }
            .map { it.kind to it.site }.toSet()
        return outgoing.filter {
            it.kind == RelationKind.CALLS && !hint(it).isNullOrBlank() && (it.kind to it.site) !in resolved
        }
    }

    private fun hint(relationship: Relationship): String? = when (val resolution = relationship.resolution) {
        is Resolution.Resolved -> null
        is Resolution.Unresolved -> resolution.hint
        is Resolution.NotAnalysed -> resolution.hint
    }
}
