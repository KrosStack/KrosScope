package io.github.krosstack.kscope.analyzer.android.rclass

import io.github.krosstack.kscope.analyzer.android.SampleTree
import io.github.krosstack.kscope.analyzer.android.facts
import io.github.krosstack.kscope.analyzer.android.reading.UnreadableFiles
import io.github.krosstack.kscope.model.DiagnosticSeverity
import io.github.krosstack.kscope.model.Fact
import io.github.krosstack.kscope.model.FactBatch
import io.github.krosstack.kscope.model.OwnershipKind
import io.github.krosstack.kscope.model.OwnershipUnit
import io.github.krosstack.kscope.spi.AnalysisUnit
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class RClassReadFailureProbeTest {
    @Test
    fun `one unreadable resource keeps readable R declarations and reports the read failure`() {
        assertTrue(checkRecovery("app/src/main/res/values/strings.xml"))
    }

    @Test
    fun `unreadable transitive R properties leave transitivity unresolved and report the read failure`() {
        assertTrue(checkRecovery("gradle.properties"))
    }

    private fun checkRecovery(path: String): Boolean {
        val tree = SampleTree("droid", overrides = mapOf("gradle.properties" to "android.nonTransitiveRClass=false\n"))
        val synthesizer = RClassSynthesizer()
        val consumed = tree.artifacts.filter { it.type in synthesizer.descriptor.consumes }
        val unit = AnalysisUnit(OwnershipUnit(OwnershipKind.WORKSPACE, "workspace"), consumed, null, null)
        val files = UnreadableFiles(tree.files, path)
        val request = tree.requestFor(listOf(unit)).copy(files = files)
        val failed = mutableListOf<FactBatch>()
        val sources = synthesizer.synthesize(request) { failed += it }
        assertEquals(
            listOf(
                "android-r/sample/droid/app/R.java",
                "android-r/sample/droid/lib/R.java",
                "android-r/sample/droid/util/R.java",
            ),
            sources.sourcesByOwner.values.flatten().map { it.virtualPath },
        )
        val errors = failed.facts().filterIsInstance<Fact.OfDiagnostic>().filter {
            it.value.severity == DiagnosticSeverity.ERROR
        }
        assertEquals(listOf("android.r.unreadable"), errors.map { it.value.code.value })
        assertEquals(setOf(unit.owner), sources.incompleteOwners)
        assertEquals(true, errors.all { path in it.value.message })
        files.restore()
        val recovered = mutableListOf<FactBatch>()
        val recoveredSources = synthesizer.synthesize(request) { recovered += it }
        val expected = tree.synthesize(synthesizer)
        assertEquals(emptySet(), recoveredSources.incompleteOwners)
        assertEquals(expected.first, recovered)
        return expected.second == recoveredSources.sourcesByOwner.values.flatten()
    }
}
