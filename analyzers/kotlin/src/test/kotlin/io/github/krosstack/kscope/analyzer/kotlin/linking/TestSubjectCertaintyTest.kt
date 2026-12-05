package io.github.krosstack.kscope.analyzer.kotlin.linking

import io.github.krosstack.kscope.model.Certainty
import io.github.krosstack.kscope.model.EvidenceClass
import io.github.krosstack.kscope.model.RelationKind
import io.github.krosstack.kscope.model.Resolution
import kotlin.test.Test
import kotlin.test.assertEquals

internal class TestSubjectCertaintyTest : TestSubjectBase() {
    @Test
    fun `a heuristic reference to the named class does not make the subject exact`() {
        val subject = draft.type(main, "p.app.Greeter")
        val greet = draft.function(main, "p.app.Greeter.greet", container = subject)
        val greeterTest = testClass("p.app.GreeterTest")
        val method = draft.function(test, "p.app.GreeterTest.greets", testFlag, greeterTest)
        draft.relate(method, RelationKind.CALLS, greet, certainty = Certainty.HEURISTIC)

        val edge = checkNotNull(subjectOf(greeterTest))

        assertEquals(Resolution.Resolved(subject.node, Certainty.PROBABLE), edge.resolution)
        assertEquals(EvidenceClass.CONVENTION, edge.evidenceClass)
    }
}
