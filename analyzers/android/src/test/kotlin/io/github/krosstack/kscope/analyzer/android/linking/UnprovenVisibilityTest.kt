package io.github.krosstack.kscope.analyzer.android.linking

import io.github.krosstack.kscope.analyzer.android.DroidModel
import io.github.krosstack.kscope.analyzer.android.SampleTree
import io.github.krosstack.kscope.model.Certainty
import io.github.krosstack.kscope.model.RepoPath
import io.github.krosstack.kscope.model.Resolution
import io.github.krosstack.kscope.model.VariantId
import io.github.krosstack.kscope.spi.BuildModel
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

internal class UnprovenVisibilityTest {
    private val manifest = "app/src/debug/AndroidManifest.xml"
    private val target = "p.Service"

    @Test
    fun `a missing consumer variant record does not prove a dependency class is invisible`() {
        val base = DependencyVariants.model()
        val model = base.copy(variants = base.variants.filter { it.module != DroidModel.moduleId(":app") })
        assertDependencyClass(model)
    }

    @Test
    fun `a missing dependency source set record does not prove a class is invisible`() {
        val base = DependencyVariants.model()
        val model = base.copy(sourceSets = base.sourceSets.filter { it.id != DroidModel.sourceSetId(":lib", "debug") })
        assertDependencyClass(model)
    }

    @Test
    fun `an unknown consumer build type does not prove a dependency class is invisible`() {
        val base = DependencyVariants.model()
        val model = base.copy(
            variants = base.variants.map {
                if (it.module == DroidModel.moduleId(":app")) it.copy(buildType = null) else it
            },
        )
        assertDependencyClass(model)
    }

    @Test
    fun `different dependency build types leave fallback selection unknown`() {
        assertDependencyClass(stagingModel(), sourceSet = "staging")
    }

    @Test
    fun `a matching consumer variant cannot hide a class from an unmatched variant`() {
        val base = DependencyVariants.model(flavors = listOf("free", "paid"), dependencyFlavors = listOf("free"))
        assertDependencyClass(base, sourceSet = "release")
    }

    private fun assertDependencyClass(model: BuildModel, sourceSet: String = "debug") {
        val tree = SampleTree(
            "droid",
            model = model,
            overrides = mapOf(
                manifest to "<manifest xmlns:android=\"http://schemas.android.com/apk/res/android\">" +
                    "<application><service android:name=\"$target\"/></application></manifest>",
            ),
        )
        val answer = ClassAnswers(tree, listOf(declared(target, ":lib", sourceSet))).of(target, inFile = manifest)
        assertIs<Resolution.Resolved>(answer.resolution)
        assertEquals(":lib@$sourceSet:p/Service#", answer.targetText())
        assertEquals(Certainty.EXACT, answer.certaintyOf())
    }

    private fun stagingModel(): BuildModel {
        val base = DependencyVariants.model()
        val debug = base.variants.single { it.module == DroidModel.moduleId(":lib") && it.buildType == "debug" }
        val staging = debug.copy(
            id = VariantId("${debug.module.value}#variant/staging"),
            name = "staging",
            buildType = "staging",
        )
        return base.copy(
            variants = base.variants.map { if (it.id == debug.id) staging else it },
            sourceSets = base.sourceSets.map { sourceSet ->
                val updated = sourceSet.copy(
                    variants = sourceSet.variants.map { if (it == debug.id) staging.id else it },
                )
                if (sourceSet.id == DroidModel.sourceSetId(":lib", "debug")) {
                    updated.copy(
                        id = DroidModel.sourceSetId(":lib", "staging"),
                        name = "staging",
                        roots = sourceSet.roots.map {
                            it.copy(directory = RepoPath(it.directory.value.replace("/debug/", "/staging/")))
                        },
                    )
                } else {
                    updated
                }
            },
        )
    }
}
