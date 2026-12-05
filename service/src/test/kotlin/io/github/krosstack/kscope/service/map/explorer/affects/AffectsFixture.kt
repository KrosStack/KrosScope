package io.github.krosstack.kscope.service.map.explorer.affects

import io.github.krosstack.kscope.model.NodeRef
import io.github.krosstack.kscope.model.Symbol
import io.github.krosstack.kscope.retrieval.ChangeScope
import io.github.krosstack.kscope.retrieval.ImpactEntry
import io.github.krosstack.kscope.retrieval.ImpactResult
import io.github.krosstack.kscope.service.map.explorer.RelationsWorld

internal class AffectsFixture {
    val world = RelationsWorld()
    val subject = world.symbol(":app", "Subject", "kotlin.class")
    val first = world.symbol(":one", "First", "kotlin.class")
    val member = world.symbol(":one", "run", owner = first)
    val second = world.symbol(":two", "alpha")
    val test = world.testSymbol(":one", "checksSubject")
    val map = world.map()
    val node = "f:repo//app/main/Subject.kt"

    fun selection(symbol: String? = subject.id.value): AffectsSelection =
        checkNotNull(AffectsSelection.of(map.explorer, node, symbol))

    fun entry(symbol: Symbol, distance: Int = 1, certainty: String = "exact"): ImpactEntry =
        ImpactEntry(NodeRef.OfSymbol(symbol.id), distance, certainty, emptyList())

    fun result(entries: List<ImpactEntry> = emptyList()): ImpactResult = ImpactResult(
        requested = subject.id.value,
        roots = listOf(NodeRef.OfSymbol(subject.id)),
        affected = entries,
        scope = ChangeScope(emptyList(), emptyList(), emptyList(), emptyList(), emptyList(), false),
        tests = entries.filter { it.node == NodeRef.OfSymbol(test.id) }
            .map { checkNotNull(test.declaration).artifact }.distinct(),
        unresolved = emptyList(),
    )
}
