package io.github.krosstack.kscope.diagram.relation

import io.github.krosstack.kscope.diagram.dependency.ModuleDependencyKind
import io.github.krosstack.kscope.model.RelationKind

internal class RelationTally {
    private val counts = IntArray(RelationKind.entries.size)
    private var fromTests = false
    private var fromShipped = false

    fun include(link: SummedLink) {
        if (link.kind !in IGNORED && link.count > 0) {
            counts[link.kind.ordinal] += link.count
            provenance(link)
        }
    }

    fun facts(): RelationFacts = RelationFacts(
        uses = USE_KINDS.sumOf { counts[it.ordinal] },
        bindings = counts[RelationKind.BINDS.ordinal],
        isDeclared = counts[RelationKind.DEPENDS_ON.ordinal] > 0,
        isOnlyFromTests = fromTests && !fromShipped,
        other = OTHER_KINDS.sumOf { counts[it.ordinal] },
    )

    private fun provenance(link: SummedLink) {
        val isTest = if (link.kind == RelationKind.DEPENDS_ON) {
            link.dependencyKind == ModuleDependencyKind.TEST
        } else {
            link.isFromTests
        }
        if (isTest) fromTests = true else fromShipped = true
    }

    private companion object {
        val IGNORED = setOf(RelationKind.CONTAINS, RelationKind.IMPORTS, RelationKind.CO_CHANGES_WITH)
        val OTHER_KINDS = setOf(RelationKind.BINDS, RelationKind.GENERATES, RelationKind.TESTS)
        val USE_KINDS = setOf(
            RelationKind.CALLS,
            RelationKind.REFERENCES,
            RelationKind.TYPE_USES,
            RelationKind.EXTENDS,
            RelationKind.IMPLEMENTS,
            RelationKind.OVERRIDES,
        )
    }
}
