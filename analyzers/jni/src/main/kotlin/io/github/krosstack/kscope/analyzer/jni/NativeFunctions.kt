package io.github.krosstack.kscope.analyzer.jni

import io.github.krosstack.kscope.model.Certainty
import io.github.krosstack.kscope.model.EvidenceClass
import io.github.krosstack.kscope.model.Fact
import io.github.krosstack.kscope.model.NodeRef
import io.github.krosstack.kscope.model.ParsedSymbolId
import io.github.krosstack.kscope.model.ReasonCode
import io.github.krosstack.kscope.model.RelationKind
import io.github.krosstack.kscope.model.Relationship
import io.github.krosstack.kscope.model.Resolution
import io.github.krosstack.kscope.model.Symbol
import io.github.krosstack.kscope.model.SymbolId
import io.github.krosstack.kscope.spi.graph.GraphReader
import io.github.krosstack.kscope.spi.graph.SymbolQuery

private const val ALL = Int.MAX_VALUE
private const val DEFINITION = "definition"

/** The native functions of the workspace by name, and whether it has any native source at all. */
internal class NativeFunctions(graph: GraphReader) {
    private val hasSources = graph.artifacts().any { it.type in NativeArtifactTypes.sources }
    private val byName: Map<String, List<Symbol>> = graph
        .symbols(SymbolQuery(kindId = NATIVE_FUNCTION_KIND, limit = ALL)).groupBy { it.name }

    fun bindings(contract: JniContract, contractId: SymbolId, isOverloaded: Boolean): List<Fact> {
        val candidates = contract.namesByClass.flatten().flatMap { byName[it.value].orEmpty() }.distinct()
        val scoped = rankedByModule(candidates.filter(::isDefinition), moduleOf(contract.external))
        val definitions = contract.namesByClass.flatMap { preferredDefinitions(it, scoped) }.distinct()
        val chosen = definitions.ifEmpty { candidates }
        val relationships = if (chosen.isEmpty()) {
            listOf(unmatched(contract, contractId))
        } else {
            chosen.map { resolved(contract, contractId, it, certaintyOf(contract, it, definitions.size, isOverloaded)) }
        }
        return relationships.map { Fact.OfRelationship(it) }
    }

    private fun preferredDefinitions(names: List<JniName>, definitions: List<Symbol>): List<Symbol> {
        val shortForm = definitions.filter { it.name == names.first().value }
        return shortForm.ifEmpty { definitions.filter { symbol -> names.any { it.value == symbol.name } } }
    }

    private fun isDefinition(symbol: Symbol) = symbol.attributes[ROLE_ATTRIBUTE] == DEFINITION

    private fun rankedByModule(definitions: List<Symbol>, module: String?): List<Symbol> =
        definitions.filter { moduleOf(it) == module }.ifEmpty { definitions }

    private fun certaintyOf(contract: JniContract, native: Symbol, definitions: Int, isOverloaded: Boolean): Certainty {
        val name = contract.nameOf(native.name)
        val isDefinition = isDefinition(native)
        val isAmbiguous = isDefinition && definitions > 1
        val isGuessedClass = name?.isCertain == false
        val isAmbiguousName = isOverloaded && name?.isLong == false
        val isDoubtful = !isDefinition || isAmbiguous || isGuessedClass || isAmbiguousName ||
            !contract.hasKnownParameters
        return if (isDoubtful) Certainty.PROBABLE else Certainty.EXACT
    }

    private fun resolved(contract: JniContract, from: SymbolId, native: Symbol, certainty: Certainty) =
        binding(contract, from, Resolution.Resolved(NodeRef.OfSymbol(native.id), certainty))

    private fun unmatched(contract: JniContract, from: SymbolId): Relationship {
        val resolution = if (hasSources) {
            Resolution.Unresolved(contract.shortName, ReasonCode(DEFINITION_NOT_FOUND))
        } else {
            Resolution.NotAnalysed(contract.shortName, ReasonCode(NATIVE_SIDE_NOT_ANALYSED))
        }
        return binding(contract, from, resolution)
    }

    private fun binding(contract: JniContract, from: SymbolId, resolution: Resolution) = Relationship(
        from = NodeRef.OfSymbol(from),
        kind = RelationKind.BINDS,
        subKind = null,
        resolution = resolution,
        evidenceClass = EvidenceClass.CONVENTION,
        site = contract.external.nameLocation,
        scope = contract.external.scope,
    )

    private fun moduleOf(symbol: Symbol): String? = (symbol.id.identity() as? ParsedSymbolId.Valid)?.identity?.unit
}
