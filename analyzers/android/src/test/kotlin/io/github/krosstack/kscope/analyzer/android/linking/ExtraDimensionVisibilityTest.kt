package io.github.krosstack.kscope.analyzer.android.linking

import io.github.krosstack.kscope.analyzer.android.DroidModel
import io.github.krosstack.kscope.analyzer.android.SampleTree
import io.github.krosstack.kscope.model.Certainty
import io.github.krosstack.kscope.model.Resolution
import io.github.krosstack.kscope.spi.BuildModel
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

internal class ExtraDimensionVisibilityTest : LinkerTestBase() {
    private val manifest = "app/src/debug/AndroidManifest.xml"
    private val layout = "app/src/debug/res/layout/dependency.xml"
    private val target = "p.Service"

    @Test
    fun `an extra app dimension keeps dependency classes`() {
        val answer = ClassAnswers(tree(), listOf(declared(target, ":lib", "debug"))).of(target, inFile = manifest)
        assertIs<Resolution.Resolved>(answer.resolution)
        assertEquals(":lib@debug:p/Service#", answer.targetText())
        assertEquals(Certainty.EXACT, answer.certaintyOf())
    }

    @Test
    fun `an extra app dimension keeps dependency resources`() {
        val answer = link(tree()).answer("string/dependency_debug", layout)
        assertIs<Resolution.Resolved>(answer.resolution)
        assertEquals(":lib@debug:android/res/string/dependency_debug.", answer.target())
        assertEquals(Certainty.EXACT, answer.certainty())
    }

    @Test
    fun `an extra app dimension keeps scoped transitive edges`() {
        val base = DependencyVariants.extraDimensionModel()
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

    private fun tree(model: BuildModel = DependencyVariants.extraDimensionModel()): SampleTree = SampleTree(
        "droid",
        model = model,
        overrides = mapOf(
            manifest to "<manifest xmlns:android=\"http://schemas.android.com/apk/res/android\">" +
                "<application><service android:name=\"$target\"/></application></manifest>",
            layout to "<View value=\"@string/dependency_debug\"/>",
            "lib/src/debug/res/values/strings.xml" to
                "<resources><string name=\"dependency_debug\">debug</string></resources>",
        ),
    )
}
