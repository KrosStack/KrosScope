package io.github.krosstack.kscope.analyzer.android.linking

import io.github.krosstack.kscope.analyzer.android.DroidModel
import io.github.krosstack.kscope.analyzer.android.SampleTree
import io.github.krosstack.kscope.model.Certainty
import io.github.krosstack.kscope.model.Resolution
import io.github.krosstack.kscope.spi.BuildModel
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

internal class CrossModuleVisibilityTest : LinkerTestBase() {
    private val manifest = "app/src/debug/AndroidManifest.xml"
    private val layout = "app/src/debug/res/layout/dependency.xml"
    private val target = "p.Service"

    @Test
    fun `debug can bind a debug class from a dependency with its own variant ids`() {
        val answer = ClassAnswers(tree(), listOf(declared(target, ":lib", "debug"))).of(target, inFile = manifest)
        assertIs<Resolution.Resolved>(answer.resolution)
        assertEquals(":lib@debug:p/Service#", answer.targetText())
        assertEquals(Certainty.EXACT, answer.certaintyOf())
    }

    @Test
    fun `debug can resolve a debug resource from a dependency with its own variant ids`() {
        val answer = link(tree()).answer("string/dependency_debug", layout)
        assertIs<Resolution.Resolved>(answer.resolution)
        assertEquals(":lib@debug:android/res/string/dependency_debug.", answer.target())
        assertEquals(Certainty.EXACT, answer.certainty())
    }

    @Test
    fun `debug can traverse a dependency debug implementation edge`() {
        val base = DependencyVariants.model()
        val model = base.copy(
            dependencies = base.dependencies + DependencyVariants.dependency(
                ":lib",
                ":util",
                DroidModel.sourceSetId(":lib", "debug"),
            ),
        )
        val answer = ClassAnswers(tree(model), listOf(declared(target, ":util", "main")))
            .of(target, inFile = manifest)
        assertIs<Resolution.Resolved>(answer.resolution)
        assertEquals(":util@main:p/Service#", answer.targetText())
        assertEquals(Certainty.EXACT, answer.certaintyOf())
    }

    @Test
    fun `main can bind a dependency class present in one compatible variant`() {
        val path = "app/src/main/AndroidManifest.xml"
        val answer = ClassAnswers(tree(), listOf(declared(target, ":lib", "debug"))).of(target, inFile = path)
        assertIs<Resolution.Resolved>(answer.resolution)
        assertEquals(":lib@debug:p/Service#", answer.targetText())
    }

    @Test
    fun `matching flavors and build types establish compatibility across modules`() {
        val model = DependencyVariants.model(listOf("free"))
        val answer = ClassAnswers(tree(model), listOf(declared(target, ":lib", "debug")))
            .of(target, inFile = manifest)
        assertIs<Resolution.Resolved>(answer.resolution)
        assertEquals(":lib@debug:p/Service#", answer.targetText())
    }

    @Test
    fun `different dependency flavors do not prove a class is invisible`() {
        val model = DependencyVariants.model(flavors = listOf("free"), dependencyFlavors = listOf("paid"))
        val answer = ClassAnswers(tree(model), listOf(declared(target, ":lib", "debug")))
            .of(target, inFile = manifest)
        assertIs<Resolution.Resolved>(answer.resolution)
        assertEquals(":lib@debug:p/Service#", answer.targetText())
    }

    @Test
    fun `missing dependency variant records do not prove a class is invisible`() {
        val base = DependencyVariants.model()
        val model = base.copy(variants = base.variants.filter { it.module != DroidModel.moduleId(":lib") })
        val answer = ClassAnswers(tree(model), listOf(declared(target, ":lib", "debug")))
            .of(target, inFile = manifest)
        assertIs<Resolution.Resolved>(answer.resolution)
        assertEquals(":lib@debug:p/Service#", answer.targetText())
    }

    @Test
    fun `unknown dependency build types do not prove a class is invisible`() {
        val base = DependencyVariants.model()
        val model = base.copy(
            variants = base.variants.map {
                if (it.module == DroidModel.moduleId(":lib")) it.copy(buildType = null) else it
            },
        )
        val answer = ClassAnswers(tree(model), listOf(declared(target, ":lib", "debug")))
            .of(target, inFile = manifest)
        assertIs<Resolution.Resolved>(answer.resolution)
        assertEquals(":lib@debug:p/Service#", answer.targetText())
    }

    private fun tree(model: BuildModel = DependencyVariants.model()): SampleTree {
        val contents = "<manifest xmlns:android=\"http://schemas.android.com/apk/res/android\">" +
            "<application><service android:name=\"$target\"/></application></manifest>"
        return SampleTree(
            "droid",
            model = model,
            overrides = mapOf(
                manifest to contents,
                "app/src/main/AndroidManifest.xml" to contents,
                layout to "<View value=\"@string/dependency_debug\"/>",
                "lib/src/debug/res/values/strings.xml" to
                    "<resources><string name=\"dependency_debug\">debug</string></resources>",
            ),
        )
    }
}
