package io.github.krosstack.kscope.benchmark.graph

import io.github.krosstack.kscope.benchmark.gold.GoldAddress
import io.github.krosstack.kscope.model.DescriptorSegment
import io.github.krosstack.kscope.model.MethodDisambiguator
import io.github.krosstack.kscope.model.ParsedSymbolId
import io.github.krosstack.kscope.model.Symbol
import io.github.krosstack.kscope.model.SymbolEcosystem

/** Narrows declarations by all supplied identity fields. */
internal class OverloadNarrowing(private val index: GraphIndex) {
    fun matching(candidates: List<Symbol>, address: GoldAddress): OverloadCandidates {
        val scoped = bySourceSet(byModule(candidates, address), address)
        val wanted = address.signature?.let(::goldParameterTypes) ?: return OverloadCandidates(scoped)
        val exact = scoped.filter { parameterTypesOf(it) == wanted }
        return if (exact.isNotEmpty()) {
            OverloadCandidates(exact)
        } else {
            val matches = scoped.map { it to JvmOverloadSignatures(it).matches(parameterTypesOf(it), wanted) }
                .filter { it.second != JvmOverloadMatch.NO_MATCH }
            OverloadCandidates(
                symbols = matches.map { it.first },
                unresolved = matches.filter { it.second == JvmOverloadMatch.UNRESOLVED }.map { it.first.id }.toSet(),
            )
        }
    }

    fun bySignature(candidates: List<Symbol>, address: GoldAddress): List<Symbol> {
        val wanted = address.signature?.let(::goldParameterTypes) ?: return candidates
        return candidates.filter { parameterTypesOf(it) == wanted }.ifEmpty { candidates }
    }

    private fun byModule(candidates: List<Symbol>, address: GoldAddress): List<Symbol> {
        val wanted = address.module ?: return candidates
        return candidates.filter { moduleOf(it) == wanted }
    }

    private fun moduleOf(symbol: Symbol): String? {
        val identity = (symbol.id.identity() as? ParsedSymbolId.Valid)?.identity
            ?.takeIf { it.ecosystem == SymbolEcosystem.GRADLE } ?: return null
        val module = index.modulesById[identity.unit]
        val path = identity.unit.substringAfter("//", "")
        return module?.let(index::goldPathOf)
            ?: path.takeIf { ':' in it }?.let { ":" + it.replace('/', ':').trimStart(':') }
    }

    private fun bySourceSet(candidates: List<Symbol>, address: GoldAddress): List<Symbol> {
        val name = address.sourceSet ?: return candidates
        return candidates.filter { it.scope.sourceSet?.value?.endsWith("@$name") == true }
    }

    private fun goldParameterTypes(signature: String): List<String> =
        signature.removePrefix("(").removeSuffix(")").split(',').filter { it.isNotBlank() }
            .map { normalizedType(it.trim().substringAfterLast('.')) }

    private fun normalizedType(type: String): String =
        (if (FUNCTION_CLASS.matches(type)) MethodDisambiguator.FUNCTION_TYPE else type).lowercase()

    private fun parameterTypesOf(symbol: Symbol): List<String> = methodOf(symbol)?.let(::parameterTypes).orEmpty()

    private fun methodOf(symbol: Symbol): DescriptorSegment.Method? {
        val identity = (symbol.id.identity() as? ParsedSymbolId.Valid)?.identity
        return identity?.descriptor?.segments?.lastOrNull() as? DescriptorSegment.Method
    }

    private fun parameterTypes(method: DescriptorSegment.Method): List<String> =
        method.disambiguator.split(',').filter { it.isNotBlank() }.map { normalizedType(it.substringAfter(':')) }

    private companion object {
        val FUNCTION_CLASS = Regex("Function[0-9]+")
    }
}
