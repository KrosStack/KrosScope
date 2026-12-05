package io.github.krosstack.kscope.analyzer.android.viewbinding

import io.github.krosstack.kscope.analyzer.android.DroidModel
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

class LayoutReadFailureProbeTest {
    @Test
    fun `one unreadable configuration keeps readable bindings and reports the read failure`() {
        val tree = SampleTree(
            "ui",
            model = DroidModel.standard(appAttributes = mapOf("android.buildFeatures.viewBinding" to "true")),
        )
        val synthesizer = ViewBindingSynthesizer()
        val module = tree.model.modules.single { it.path == ":app" }
        val consumed = tree.artifacts.filter {
            it.type in synthesizer.descriptor.consumes && it.ref.path.value.startsWith("app/")
        }
        val unit = AnalysisUnit(OwnershipUnit(OwnershipKind.MODULE, module.id.value), consumed, null, module)
        val files = UnreadableFiles(tree.files, "app/src/main/res/layout-land/activity_main.xml")
        val request = tree.requestFor(listOf(unit)).copy(files = files)
        val failed = mutableListOf<FactBatch>()
        val sources = synthesizer.synthesize(request) { failed += it }
        assertEquals(
            listOf(
                "ActivityMainBinding.java",
                "DebugBannerBinding.java",
                "ViewBadgeBinding.java",
                "ViewRowsBinding.java",
            ),
            sources.sourcesByOwner.values.flatten().map { it.virtualPath.substringAfterLast('/') },
        )
        val errors = failed.facts().filterIsInstance<Fact.OfDiagnostic>().filter {
            it.value.severity == DiagnosticSeverity.ERROR
        }
        assertEquals(listOf("android.viewbinding.unreadable"), errors.map { it.value.code.value })
        assertEquals(setOf(unit.owner), sources.incompleteOwners)
        assertEquals(true, errors.single().value.message.contains("layout-land/activity_main.xml"))
        files.restore()
        val recovered = mutableListOf<FactBatch>()
        val recoveredSources = synthesizer.synthesize(request) { recovered += it }
        val expected = tree.synthesizeModules(synthesizer)
        assertEquals(emptySet(), recoveredSources.incompleteOwners)
        assertEquals(expected.first, recovered)
        assertEquals(expected.second, recoveredSources.sourcesByOwner.values.flatten())
    }
}
