package io.github.krosstack.kscope.diagram.flow.walk

import io.github.krosstack.kscope.diagram.flow.precedence
import io.github.krosstack.kscope.diagram.flow.read.sourceSymbol
import io.github.krosstack.kscope.diagram.flow.read.targetSymbol
import io.github.krosstack.kscope.model.NodeRef
import io.github.krosstack.kscope.model.RelationKind
import io.github.krosstack.kscope.model.Relationship
import io.github.krosstack.kscope.model.Symbol
import io.github.krosstack.kscope.model.SymbolId

internal class StarterReader(private val reader: FlowReader, private val places: FlowPlaces) {
    fun read(root: Symbol, limit: Int): Starters {
        val incoming = inherited(root.id).flatMap { reader.incoming(NodeRef.OfSymbol(it)) }
            .filter { it.stepKind() != null }
        val candidates = incoming.sortedWith(starterOrder).filter { it.sourceSymbol() != null }
            .groupBy { it.sourceSymbol() }.values.map { links ->
                val strongest = links.minBy { checkNotNull(it.stepKind()).precedence }
                strongest.copy(site = links.first().site)
            }
        val (tested, production) = candidates.partition {
            places.isTestSource(checkNotNull(it.sourceSymbol()), it.scope.sourceSet)
        }
        val chosen = StarterCandidates(reader).choose(production, limit)
        return chosen.copy(tests = tested.mapNotNull { it.sourceSymbol() }.toSet() + chosen.tests)
    }

    private fun inherited(root: SymbolId): List<SymbolId> {
        val seen = linkedSetOf(root)
        val pending = ArrayDeque(listOf(root))
        while (pending.isNotEmpty() && !reader.exhausted) {
            val overridden = reader.outgoing(NodeRef.OfSymbol(pending.removeFirst()))
                .filter { it.kind == RelationKind.OVERRIDES }.mapNotNull { it.targetSymbol() }.sortedBy { it.value }
            overridden.filter { seen.add(it) }.forEach { pending.addLast(it) }
        }
        return seen.toList()
    }

    private companion object {
        val starterOrder: Comparator<Relationship> = compareBy(
            { it.site == null },
            { it.site?.artifact?.path?.value.orEmpty() },
            { it.site?.range?.startLine ?: 0 },
            { it.site?.range?.startColumn ?: 0 },
            { it.sourceSymbol()?.value.orEmpty() },
            { it.stepKind()?.ordinal ?: 0 },
        )
    }
}
