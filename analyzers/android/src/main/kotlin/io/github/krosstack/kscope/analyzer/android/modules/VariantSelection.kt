package io.github.krosstack.kscope.analyzer.android.modules

import io.github.krosstack.kscope.model.ModuleId
import io.github.krosstack.kscope.model.Variant
import io.github.krosstack.kscope.model.VariantId

/**
 * Which variants of a dependency a consumer's variants build against, as far as the build model proves it. A variant
 * is matched by build type only when no variant of the dependency has a flavor: which flavor of a dependency fits a
 * flavor of the consumer depends on flavor dimensions, `missingDimensionStrategy` and `matchingFallbacks`, and the
 * model records none of them. Wherever the selection is not proven the answer is unknown, `null`.
 */
internal class VariantSelection(variants: List<Variant>) {
    private val byId = variants.associateBy { it.id }
    private val byModule = variants.groupBy { it.module }

    /** The variants of [dependency] that [consumers] select, or `null` when that is not proven. */
    fun select(consumers: Set<VariantId>?, dependency: ModuleId): Set<VariantId>? {
        val offered = byModule[dependency].orEmpty()
        val known = consumers?.mapNotNull(byId::get).orEmpty()
        val provable = consumers != null && known.size == consumers.size && known.isNotEmpty() &&
            offered.isNotEmpty() && offered.all { it.flavors.isEmpty() }
        val matches = known.map { consumer ->
            offered.filter { consumer.buildType != null && it.buildType == consumer.buildType }.map { it.id }
        }
        return if (provable && matches.none { it.isEmpty() }) matches.flatten().toSet() else null
    }
}
