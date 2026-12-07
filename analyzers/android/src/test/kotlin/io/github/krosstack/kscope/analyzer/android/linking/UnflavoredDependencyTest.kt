package io.github.krosstack.kscope.analyzer.android.linking

import io.github.krosstack.kscope.analyzer.android.DroidModel
import io.github.krosstack.kscope.analyzer.android.SampleTree
import io.github.krosstack.kscope.model.Certainty
import io.github.krosstack.kscope.model.Resolution
import io.github.krosstack.kscope.spi.BuildModel
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

internal class UnflavoredDependencyTest : LinkerTestBase() {
    private val manifest = "app/src/debug/AndroidManifest.xml"
    private val layout = "app/src/debug/res/layout/dependency.xml"
    private val target = "p.Service"

    @Test
    fun `flavored debug can bind an unflavored dependency debug class`() {
        val answer = ClassAnswers(tree(), listOf(declared(target, ":lib", "debug"))).of(target, inFile = manifest)
        assertIs<Resolution.Resolved>(answer.resolution)
        assertEquals(":lib@debug:p/Service#", answer.targetText())
        assertEquals(Certainty.EXACT, answer.certaintyOf())
    }

    @Test
    fun `flavored debug can resolve an unflavored dependency debug resource`() {
        val answer = link(tree()).answer("string/dependency_debug", layout)
        assertIs<Resolution.Resolved>(answer.resolution)
        assertEquals(":lib@debug:android/res/string/dependency_debug.", answer.target())
        assertEquals(Certainty.EXACT, answer.certainty())
    }

    @Test
    fun `flavored debug can traverse an unflavored dependency debug edge`() {
        val base = DependencyVariants.model(flavors = listOf("free"), dependencyFlavors = emptyList())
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
    fun `unflavored dependency variants do not prove a flavored app cannot see a release class`() {
        val answer = ClassAnswers(tree(), listOf(declared(target, ":lib", "release")))
            .of(target, inFile = manifest)
        assertIs<Resolution.Resolved>(answer.resolution)
        assertEquals(":lib@release:p/Service#", answer.targetText())
    }

    @Test
    fun `an extra dependency dimension does not prove a class is invisible`() {
        val model = DependencyVariants.model(flavors = emptyList(), dependencyFlavors = listOf("free"))
        val answer = ClassAnswers(tree(model), listOf(declared(target, ":lib", "debug")))
            .of(target, inFile = manifest)
        assertIs<Resolution.Resolved>(answer.resolution)
        assertEquals(":lib@debug:p/Service#", answer.targetText())
    }

    private fun tree(
        model: BuildModel = DependencyVariants.model(flavors = listOf("free"), dependencyFlavors = emptyList()),
    ): SampleTree {
        val contents = "<manifest xmlns:android=\"http://schemas.android.com/apk/res/android\">" +
            "<application><service android:name=\"$target\"/></application></manifest>"
        return SampleTree(
            "droid",
            model = model,
            overrides = mapOf(
                manifest to contents,
                layout to "<View value=\"@string/dependency_debug\"/>",
                "lib/src/debug/res/values/strings.xml" to
                    "<resources><string name=\"dependency_debug\">debug</string></resources>",
            ),
        )
    }
}
