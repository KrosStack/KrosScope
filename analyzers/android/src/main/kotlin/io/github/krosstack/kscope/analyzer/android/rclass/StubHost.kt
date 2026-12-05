package io.github.krosstack.kscope.analyzer.android.rclass

import io.github.krosstack.kscope.model.Platform
import io.github.krosstack.kscope.model.SourceSet
import io.github.krosstack.kscope.model.SourceSetRole
import io.github.krosstack.kscope.model.Target

/** The source set whose stub declares the `R` class of a module: its `main`, else the first main-like source set. */
internal object StubHost {
    fun of(moduleSourceSets: List<SourceSet>, targets: List<Target>): SourceSet? {
        val mains = moduleSourceSets.filter { it.role == SourceSetRole.MAIN }.sortedBy { it.id.value }
        val androidTargets = targets.filter { it.platform == Platform.ANDROID }.map { it.id }.toSet()
        return mains.firstOrNull { it.name == "main" }
            ?: mains.firstOrNull { sourceSet -> sourceSet.targets.any { it in androidTargets } }
            ?: mains.firstOrNull()
    }
}
