package io.github.krosstack.kscope.analyzer.android.linking

import io.github.krosstack.kscope.analyzer.android.DroidModel
import io.github.krosstack.kscope.analyzer.android.SampleTree
import io.github.krosstack.kscope.model.Certainty
import io.github.krosstack.kscope.model.ReasonCode
import io.github.krosstack.kscope.model.Relationship
import io.github.krosstack.kscope.model.RepoPath
import io.github.krosstack.kscope.model.Resolution
import io.github.krosstack.kscope.model.SourceSet
import io.github.krosstack.kscope.model.SourceSetId
import io.github.krosstack.kscope.model.SourceSetRole
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

internal class TestFixtureVisibilityTest {
    @Test
    fun `production consumers retain another module test fixtures`() {
        val answer = answer(":lib", SourceSetRole.MAIN, SourceSetRole.TEST_FIXTURES)
        assertIs<Resolution.Resolved>(answer.resolution)
        assertEquals(":lib@testFixtures:p/Service#", answer.targetText())
        assertEquals(Certainty.EXACT, answer.certaintyOf())
    }

    @Test
    fun `unit tests retain their own module test fixtures`() {
        val answer = answer(":app", SourceSetRole.UNIT_TEST, SourceSetRole.TEST_FIXTURES)
        assertIs<Resolution.Resolved>(answer.resolution)
        assertEquals(":app@testFixtures:p/Service#", answer.targetText())
    }

    @Test
    fun `instrumented tests retain their own module test fixtures`() {
        val answer = answer(":app", SourceSetRole.INSTRUMENTED_TEST, SourceSetRole.TEST_FIXTURES)
        assertIs<Resolution.Resolved>(answer.resolution)
        assertEquals(":app@testFixtures:p/Service#", answer.targetText())
    }

    @Test
    fun `production cannot see its own module test fixtures`() {
        val answer = answer(":app", SourceSetRole.MAIN, SourceSetRole.TEST_FIXTURES)
        assertEquals(Resolution.Unresolved("p.Service", ReasonCode("jvm.class.not-found")), answer.resolution)
    }

    @Test
    fun `unit tests cannot see their own module instrumented tests`() {
        val answer = answer(":app", SourceSetRole.UNIT_TEST, SourceSetRole.INSTRUMENTED_TEST)
        assertEquals(Resolution.Unresolved("p.Service", ReasonCode("jvm.class.not-found")), answer.resolution)
    }

    @Test
    fun `instrumented tests cannot see their own module unit tests`() {
        val answer = answer(":app", SourceSetRole.INSTRUMENTED_TEST, SourceSetRole.UNIT_TEST)
        assertEquals(Resolution.Unresolved("p.Service", ReasonCode("jvm.class.not-found")), answer.resolution)
    }

    private fun answer(module: String, consumerRole: SourceSetRole, candidateRole: SourceSetRole): Relationship {
        val base = DependencyVariants.model()
        val main = base.sourceSets.single { it.id == DroidModel.sourceSetId(":app", "debug") }
        val consumer = sourceSet(main, consumerRole)
        val template = base.sourceSets.single { it.id == DroidModel.sourceSetId(module, "debug") }
        val candidate = sourceSet(template, candidateRole)
        val manifest = "app/src/${consumer.name}/AndroidManifest.xml"
        val tree = SampleTree(
            "droid",
            model = base.copy(sourceSets = base.sourceSets.filter { it.id != consumer.id } + consumer + candidate),
            overrides = mapOf(
                manifest to "<manifest><application><service android:name=\"p.Service\" " +
                    "xmlns:android=\"http://schemas.android.com/apk/res/android\"/></application></manifest>",
            ),
        )
        return ClassAnswers(tree, listOf(declared("p.Service", module, candidate.name)))
            .of("p.Service", inFile = manifest)
    }

    private fun sourceSet(template: SourceSet, role: SourceSetRole): SourceSet = template.copy(
        id = SourceSetId("${template.module.value}@${name(role)}"),
        name = name(role),
        role = role,
        roots = template.roots.map {
            it.copy(directory = RepoPath(it.directory.value.replace("/debug/", "/${name(role)}/")))
        },
    )

    private fun name(role: SourceSetRole): String = when (role) {
        SourceSetRole.MAIN -> "debug"
        SourceSetRole.UNIT_TEST -> "testDebug"
        SourceSetRole.INSTRUMENTED_TEST -> "androidTestDebug"
        SourceSetRole.TEST_FIXTURES -> "testFixtures"
    }
}
