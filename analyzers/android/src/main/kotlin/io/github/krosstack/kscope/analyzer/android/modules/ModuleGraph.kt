package io.github.krosstack.kscope.analyzer.android.modules

import io.github.krosstack.kscope.model.ModuleId
import io.github.krosstack.kscope.model.NodeRef
import io.github.krosstack.kscope.model.RelationKind
import io.github.krosstack.kscope.model.Relationship
import io.github.krosstack.kscope.model.Resolution
import io.github.krosstack.kscope.model.SourceSet
import io.github.krosstack.kscope.model.SourceSetId
import io.github.krosstack.kscope.model.SourceSetRole
import io.github.krosstack.kscope.model.Variant
import io.github.krosstack.kscope.model.VariantId

/** Which modules a module depends on, directly and transitively, read from the `DEPENDS_ON` edges of the build. */
internal class ModuleGraph(
    sourceSets: List<SourceSet>,
    relationships: List<Relationship>,
    variants: List<Variant> = emptyList(),
) {
    private val moduleOfSourceSet: Map<SourceSetId, ModuleId> = sourceSets.associate { it.id to it.module }
    private val variantsOfSourceSet: Map<SourceSetId, Set<VariantId>> =
        sourceSets.associate { it.id to it.variants.toSet() }
    private val testsOnly: Set<SourceSetId> = sourceSets
        .filter { it.role == SourceSetRole.UNIT_TEST || it.role == SourceSetRole.INSTRUMENTED_TEST }
        .map { it.id }
        .toSet()
    private val selection = VariantSelection(variants)
    private val dependencies: Map<ModuleId, List<ModuleEdge>> = relationships
        .filter { it.kind == RelationKind.DEPENDS_ON }
        .filter { it.attributes["gradle.dependency.role"] != "processor" }
        .mapNotNull(::edgeOf)
        .filter { it.from != it.to }
        .groupBy { it.from }

    /**
     * The modules [module] depends on transitively, nearest first, modules at one distance ordered by id. A dependency
     * that [module] itself declares in a source set is followed only when [isApplicable] accepts that source set, so
     * that a `debugImplementation` is not a dependency of a release. A dependency that another module declares in a
     * source set of some variants is followed only when the build model proves that a variant among them is the one
     * selected for [variants], the variants of [module] that the closure is asked for, or when that is unknown. A
     * dependency that another module declares for its own tests is never followed: tests are not consumed.
     */
    fun closure(
        module: ModuleId,
        variants: Set<VariantId>? = null,
        isApplicable: (SourceSetId?) -> Boolean = { true },
    ): List<ModuleId> {
        val selected = selections(module, variants, isApplicable)
        val reached = linkedSetOf(module)
        var frontier = listOf(module)
        val ordered = mutableListOf<ModuleId>()
        while (frontier.isNotEmpty()) {
            frontier = frontier.flatMap { from -> targetsOf(from, module, selected[from], isApplicable) }.distinct()
                .filter(reached::add).sortedBy { it.value }
            ordered += frontier
        }
        return ordered
    }

    private fun selections(
        root: ModuleId,
        variants: Set<VariantId>?,
        isApplicable: (SourceSetId?) -> Boolean,
    ): Map<ModuleId, Set<VariantId>?> {
        val selected = hashMapOf<ModuleId, Set<VariantId>?>(root to variants)
        val pending = ArrayDeque(listOf(root))
        while (pending.isNotEmpty()) {
            val from = pending.removeFirst()
            for (edge in edgesOf(from, root, selected[from], isApplicable).filter { it.to != root }) {
                val offered = selection.select(seeing(edge.declaredIn, selected[from]), edge.to)
                val merged = if (edge.to in selected) merge(selected[edge.to], offered) else offered
                if (edge.to !in selected || merged != selected[edge.to]) {
                    selected[edge.to] = merged
                    pending.addLast(edge.to)
                }
            }
        }
        return selected
    }

    private fun seeing(declaredIn: SourceSetId?, consumers: Set<VariantId>?): Set<VariantId>? {
        val declaring = declaredIn?.let(variantsOfSourceSet::get).orEmpty()
        return consumers?.intersect(declaring)?.takeIf { it.isNotEmpty() } ?: consumers
    }

    private fun merge(first: Set<VariantId>?, second: Set<VariantId>?): Set<VariantId>? =
        if (first == null || second == null) null else first + second

    private fun targetsOf(
        from: ModuleId,
        root: ModuleId,
        selected: Set<VariantId>?,
        isApplicable: (SourceSetId?) -> Boolean,
    ): List<ModuleId> = edgesOf(from, root, selected, isApplicable).map { it.to }

    private fun edgesOf(
        from: ModuleId,
        root: ModuleId,
        selected: Set<VariantId>?,
        isApplicable: (SourceSetId?) -> Boolean,
    ): List<ModuleEdge> = dependencies[from].orEmpty().filter {
        if (from == root) isApplicable(it.declaredIn) else holdsFor(it.declaredIn, selected)
    }

    private fun holdsFor(declaredIn: SourceSetId?, selected: Set<VariantId>?): Boolean {
        val declaring = declaredIn?.let(variantsOfSourceSet::get).orEmpty()
        val known = selected == null || declaring.isEmpty() || declaring.any { it in selected }
        return declaredIn !in testsOnly && known
    }

    private fun edgeOf(edge: Relationship): ModuleEdge? {
        val from = moduleOf(edge.from)
        val to = (edge.resolution as? Resolution.Resolved)?.target?.let(::moduleOf)
        return if (from != null && to != null) ModuleEdge(from, to, edge.scope.sourceSet) else null
    }

    private fun moduleOf(node: NodeRef): ModuleId? = when (node) {
        is NodeRef.OfModule -> node.id
        is NodeRef.OfSourceSet -> moduleOfSourceSet[node.id]
        is NodeRef.OfSymbol, is NodeRef.OfArtifact, is NodeRef.OfExternal -> null
    }
}
