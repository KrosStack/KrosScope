package io.github.krosstack.kscope.analyzer.kotlin.linking

import io.github.krosstack.kscope.model.Certainty
import io.github.krosstack.kscope.model.EvidenceClass
import io.github.krosstack.kscope.model.RelationKind
import io.github.krosstack.kscope.model.Resolution
import io.github.krosstack.kscope.model.SourceSetRole
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

internal class TestSubjectVariantProbeTest : TestSubjectBase() {
    private val free = draft.sourceSet(
        ":app",
        "free",
        SetShape(variants = listOf("freeDebug"), targets = listOf("android")),
    )
    private val paid = draft.sourceSet(
        ":app",
        "paid",
        SetShape(variants = listOf("paidDebug"), targets = listOf("android")),
    )
    private val paidTest = draft.sourceSet(
        ":app",
        "paidTest",
        SetShape(SourceSetRole.UNIT_TEST, variants = listOf("paidDebug"), targets = listOf("android")),
    )

    @Test
    fun `an exact paid reference selects the paid subject instead of the free declaration`() {
        draft.type(free, "p.Branding")
        val subject = draft.type(paid, "p.Branding")
        val brandingTest = draft.type(paidTest, "p.BrandingTest", testFlag)
        draft.relate(brandingTest, RelationKind.TYPE_USES, subject)

        val edge = checkNotNull(subjectOf(brandingTest))

        assertEquals(Resolution.Resolved(subject.node, Certainty.EXACT), edge.resolution)
        assertEquals(EvidenceClass.COMPILER, edge.evidenceClass)
    }

    @Test
    fun `a paid test cannot name a subject declared only in the free variant`() {
        draft.type(free, "p.Branding")
        val brandingTest = draft.type(paidTest, "p.BrandingTest", testFlag)

        assertNull(subjectOf(brandingTest))
    }

    @Test
    fun `unknown variants do not choose between same named source declarations`() {
        draft.type(free, "p.Branding")
        draft.type(paid, "p.Branding")

        assertNull(subjectOf(testClass("p.BrandingTest")))
    }

    @Test
    fun `a reference to a free declaration cannot confirm the paid subject as exact`() {
        val other = draft.type(free, "p.Branding")
        val subject = draft.type(paid, "p.Branding")
        val brandingTest = draft.type(paidTest, "p.BrandingTest", testFlag)
        draft.relate(brandingTest, RelationKind.TYPE_USES, other)

        val edge = checkNotNull(subjectOf(brandingTest))

        assertEquals(Resolution.Resolved(subject.node, Certainty.PROBABLE), edge.resolution)
        assertEquals(EvidenceClass.CONVENTION, edge.evidenceClass)
    }
}
