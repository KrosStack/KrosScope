package io.github.krosstack.kscope.analyzer.kotlin.linking

import io.github.krosstack.kscope.model.Certainty
import io.github.krosstack.kscope.model.EvidenceClass
import io.github.krosstack.kscope.model.Platform
import io.github.krosstack.kscope.model.RelationKind
import io.github.krosstack.kscope.model.Resolution
import io.github.krosstack.kscope.model.SourceSetRole
import kotlin.test.Test
import kotlin.test.assertEquals

internal class TestSubjectDependencyVariantTest : TestSubjectBase() {
    private val appTest = draft.sourceSet(
        ":app",
        "testDebug",
        SetShape(SourceSetRole.UNIT_TEST, variants = listOf("debug"), targets = listOf("android")),
    )
    private val library = draft.sourceSet(
        ":lib",
        "debug",
        SetShape(variants = listOf("debug"), targets = listOf("android")),
    )

    init {
        draft.target(":app", "android", Platform.ANDROID)
        draft.target(":lib", "android", Platform.ANDROID)
        draft.dependency(":app", ":lib")
    }

    @Test
    fun `an Android test names a subject in a dependency with its own variant IDs`() {
        val subject = draft.type(library, "p.lib.Foo")
        val fooTest = draft.type(appTest, "p.app.FooTest", testFlag)

        val edge = subjectOf(fooTest)

        assertEquals(Resolution.Resolved(subject.node, Certainty.PROBABLE), edge?.resolution)
        assertEquals(EvidenceClass.CONVENTION, edge?.evidenceClass)
        assertEquals("name", edge?.attributes?.get("tests.subject-basis"))
    }

    @Test
    fun `an exact reference confirms the named Android dependency subject`() {
        val subject = draft.type(library, "p.lib.Foo")
        val fooTest = draft.type(appTest, "p.app.FooTest", testFlag)
        draft.relate(fooTest, RelationKind.TYPE_USES, subject)

        val edge = subjectOf(fooTest)

        assertEquals(Resolution.Resolved(subject.node, Certainty.EXACT), edge?.resolution)
        assertEquals(EvidenceClass.COMPILER, edge?.evidenceClass)
        assertEquals("name", edge?.attributes?.get("tests.subject-basis"))
    }
}
