package io.github.krosstack.kscope.analyzer.android.linking

import io.github.krosstack.kscope.analyzer.android.DroidModel
import io.github.krosstack.kscope.model.RepoPath
import io.github.krosstack.kscope.model.SourceSet
import io.github.krosstack.kscope.model.SourceSetRole
import io.github.krosstack.kscope.model.Variant
import io.github.krosstack.kscope.spi.BuildModel

internal object VariantScenes {
    private val names = mapOf(
        SourceSetRole.TEST_FIXTURES to "testFixtures",
        SourceSetRole.UNIT_TEST to "test",
        SourceSetRole.INSTRUMENTED_TEST to "androidTest",
    )

    fun scene(
        flavors: List<String> = emptyList(),
        dependencyFlavors: List<String> = flavors,
        consumerBuildType: String = "release",
        edgeRole: SourceSetRole? = null,
        consumerVariantsRecorded: Boolean = true,
    ): BuildModel {
        val base = DependencyVariants.model(flavors, dependencyFlavors)
        val app = DroidModel.moduleId(":app")
        val debug = base.sourceSets.single { it.id == DroidModel.sourceSetId(":app", "debug") }
        val variants = base.variants.map { retyped(it, consumerBuildType) }
        val consumers = variants.filter { it.module == app && it.buildType == consumerBuildType }
        val name = consumerBuildType
        val release = debug.copy(
            id = DroidModel.sourceSetId(":app", name),
            name = name,
            roots = debug.roots.map {
                it.copy(directory = RepoPath(it.directory.value.replace("/debug/", "/$name/")))
            },
            variants = if (consumerVariantsRecorded) consumers.map { it.id } else emptyList(),
        )
        val declaring = declaringSourceSet(base, edgeRole)
        return base.copy(
            variants = variants,
            sourceSets = base.sourceSets + release + listOfNotNull(declaring.takeIf { edgeRole != null }),
            dependencies = base.dependencies + DependencyVariants.dependency(":lib", ":util", declaring.id),
        )
    }

    private fun retyped(variant: Variant, buildType: String): Variant {
        val renamed = variant.module == DroidModel.moduleId(":app") && variant.buildType == "release" &&
            buildType != "release"
        return if (renamed) variant.copy(name = buildType, buildType = buildType) else variant
    }

    private fun declaringSourceSet(base: BuildModel, role: SourceSetRole?): SourceSet {
        val debug = base.sourceSets.single { it.id == DroidModel.sourceSetId(":lib", "debug") }
        val name = names[role] ?: return debug
        return debug.copy(
            id = DroidModel.sourceSetId(":lib", name),
            name = name,
            role = checkNotNull(role),
            variants = base.variants.filter { it.module == debug.module }.map { it.id },
        )
    }
}
