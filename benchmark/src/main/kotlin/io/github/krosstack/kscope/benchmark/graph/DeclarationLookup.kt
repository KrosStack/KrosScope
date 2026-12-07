package io.github.krosstack.kscope.benchmark.graph

import io.github.krosstack.kscope.benchmark.gold.GoldAddress
import io.github.krosstack.kscope.model.Symbol
import io.github.krosstack.kscope.model.SymbolId

/**
 * Finds the symbol a code address names. The file, qualified name and supplied identity fields select the candidates;
 * the line chooses among those that remain. A constructor of a class that declares none is the class, and a member
 * the compiler makes is attributed to its class, as the analyzer does.
 */
internal class DeclarationLookup(private val index: GraphIndex) {
    private val overloads = OverloadNarrowing(index)

    fun find(address: GoldAddress): Lookup {
        val inFile = address.file?.let { index.symbolsByPath[it] }.orEmpty()
        val declaration = if (address.compilerGenerated) address.copy(signature = null) else address
        return when {
            address.file == null -> Lookup.Missing(UnmappedReason.INCOMPLETE_ADDRESS)
            inFile.isEmpty() -> Lookup.Missing(UnmappedReason.NO_SYMBOL_IN_FILE)
            else -> choose(overloads.matching(candidates(address, inFile), declaration), address)
        }
    }

    private fun candidates(address: GoldAddress, inFile: List<Symbol>): List<Symbol> {
        val fqName = address.fqName.orEmpty()
        val isConstructor = address.kind?.contains(CONSTRUCTOR) == true
        return when {
            address.compilerGenerated -> named(inFile, fqName.substringBeforeLast('.'))
            isConstructor -> named(inFile, "$fqName.$INIT").ifEmpty { named(inFile, fqName) }
            else -> named(inFile, fqName)
        }
    }

    private fun named(symbols: List<Symbol>, qualifiedName: String) =
        symbols.filter { it.qualifiedName == qualifiedName }

    private fun choose(candidates: OverloadCandidates, address: GoldAddress): Lookup {
        val onLine = candidates.symbols.filter { startsOnLine(it, address.line) }
        return when {
            candidates.symbols.isEmpty() -> Lookup.Missing(UnmappedReason.NO_MATCHING_SYMBOL)
            onLine.isNotEmpty() -> narrowed(onLine, candidates.unresolved, approximate = false)
            else -> narrowed(candidates.symbols, candidates.unresolved, approximate = true)
        }
    }

    private fun narrowed(candidates: List<Symbol>, unresolved: Set<SymbolId>, approximate: Boolean): Lookup = when {
        candidates.any { it.id in unresolved } -> Lookup.Missing(UnmappedReason.JVM_OVERLOAD_PARAMETERS_UNRESOLVED)
        candidates.size != 1 -> Lookup.Missing(UnmappedReason.AMBIGUOUS)
        else -> Lookup.Single(candidates.single(), approximate)
    }

    private fun startsOnLine(symbol: Symbol, line: Int?): Boolean =
        line != null && (symbol.nameLocation ?: symbol.declaration)?.range?.startLine == line

    private companion object {
        const val CONSTRUCTOR = "constructor"
        const val INIT = "<init>"
    }
}
