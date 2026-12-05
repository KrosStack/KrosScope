package io.github.krosstack.kscope.analyzer.android.linking

import io.github.krosstack.kscope.analyzer.android.SampleTree
import io.github.krosstack.kscope.model.Certainty
import io.github.krosstack.kscope.model.ReasonCode
import io.github.krosstack.kscope.model.Relationship
import io.github.krosstack.kscope.model.Resolution
import io.github.krosstack.kscope.model.SourceSetRole
import io.github.krosstack.kscope.spi.BuildModel
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

internal class DependencyVariantSelectionTest {
    private val target = "p.Service"
    private val notFound = Resolution.Unresolved(target, ReasonCode("jvm.class.not-found"))

    @Test
    fun `a release app does not bind a class that only the debug edge of its dependency reaches`() {
        val answer = answer(VariantScenes.scene(), "release")
        assertEquals(notFound, answer.resolution)
    }

    @Test
    fun `a debug app binds a class that the debug edge of its dependency reaches`() {
        val answer = answer(VariantScenes.scene(), "debug")
        assertIs<Resolution.Resolved>(answer.resolution)
        assertEquals(":util@main:p/Service#", answer.targetText())
        assertEquals(Certainty.EXACT, answer.certaintyOf())
    }

    @Test
    fun `a flavored release app does not bind a class of the debug edge of an unflavored dependency`() {
        val answer = answer(VariantScenes.scene(flavors = listOf("free"), dependencyFlavors = emptyList()), "release")
        assertEquals(notFound, answer.resolution)
    }

    @Test
    fun `a flavored debug app binds a class of the debug edge of an unflavored dependency`() {
        val answer = answer(VariantScenes.scene(flavors = listOf("free"), dependencyFlavors = emptyList()), "debug")
        assertIs<Resolution.Resolved>(answer.resolution)
        assertEquals(Certainty.EXACT, answer.certaintyOf())
    }

    @Test
    fun `a dependency with a flavor that the app lacks keeps its scoped edge for every build type`() {
        val answer = answer(VariantScenes.scene(flavors = emptyList(), dependencyFlavors = listOf("free")), "release")
        assertIs<Resolution.Resolved>(answer.resolution)
        assertEquals(Certainty.EXACT, answer.certaintyOf())
    }

    @Test
    fun `a build type that the dependency lacks keeps its scoped edge`() {
        val answer = answer(VariantScenes.scene(consumerBuildType = "staging"), "staging")
        assertIs<Resolution.Resolved>(answer.resolution)
        assertEquals(Certainty.EXACT, answer.certaintyOf())
    }

    @Test
    fun `an edge declared in the test fixtures of a dependency is kept for a release app`() {
        val answer = answer(VariantScenes.scene(edgeRole = SourceSetRole.TEST_FIXTURES), "release")
        assertIs<Resolution.Resolved>(answer.resolution)
        assertEquals(":util@main:p/Service#", answer.targetText())
    }

    @Test
    fun `an edge declared in the tests of a dependency is not followed for any app variant`() {
        val answers = listOf(SourceSetRole.UNIT_TEST, SourceSetRole.INSTRUMENTED_TEST).flatMap { role ->
            listOf("debug", "release").map { answer(VariantScenes.scene(edgeRole = role), it).resolution }
        }
        assertEquals(List(answers.size) { notFound }, answers)
    }

    @Test
    fun `an app source set without recorded variants keeps the scoped edge of its dependency`() {
        val answer = answer(VariantScenes.scene(consumerVariantsRecorded = false), "release")
        assertIs<Resolution.Resolved>(answer.resolution)
        assertEquals(Certainty.EXACT, answer.certaintyOf())
    }

    private fun answer(model: BuildModel, sourceSet: String): Relationship {
        val manifest = "app/src/$sourceSet/AndroidManifest.xml"
        val contents = "<manifest xmlns:android=\"http://schemas.android.com/apk/res/android\">" +
            "<application><service android:name=\"$target\"/></application></manifest>"
        val tree = SampleTree("droid", model = model, overrides = mapOf(manifest to contents))
        return ClassAnswers(tree, listOf(declared(target, ":util", "main"))).of(target, inFile = manifest)
    }
}
