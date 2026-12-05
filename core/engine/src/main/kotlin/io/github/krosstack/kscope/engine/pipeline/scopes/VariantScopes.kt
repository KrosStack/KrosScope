package io.github.krosstack.kscope.engine.pipeline.scopes

import io.github.krosstack.kscope.model.Fact
import io.github.krosstack.kscope.model.Scope
import io.github.krosstack.kscope.model.SourceSet

internal class VariantScopes(sourceSets: List<SourceSet>) {
    private val variants = sourceSets.associate { it.id to it.variants.singleOrNull() }.toMutableMap()

    fun stamp(facts: List<Fact>): List<Fact> {
        facts.filterIsInstance<Fact.OfSourceSet>().forEach { variants[it.value.id] = it.value.variants.singleOrNull() }
        return facts.map(::stamp)
    }

    private fun stamp(fact: Fact): Fact = when (fact) {
        is Fact.OfSymbol -> Fact.OfSymbol(fact.value.copy(scope = stamp(fact.value.scope)))

        is Fact.OfRelationship -> Fact.OfRelationship(fact.value.copy(scope = stamp(fact.value.scope)))

        is Fact.OfSymbolicReference -> Fact.OfSymbolicReference(fact.value.copy(scope = stamp(fact.value.scope)))

        is Fact.OfRepository, is Fact.OfBuildRoot, is Fact.OfModule, is Fact.OfTarget, is Fact.OfVariant,
        is Fact.OfSourceSet, is Fact.OfArtifact, is Fact.OfMetric, is Fact.OfDiagnostic,
        -> fact
    }

    private fun stamp(scope: Scope): Scope =
        if (scope.variant != null) scope else scope.copy(variant = variants[scope.sourceSet])
}
