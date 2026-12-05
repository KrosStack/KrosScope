package io.github.krosstack.kscope.service.analysis.android

import io.github.krosstack.kscope.analyzer.android.AndroidCapabilities
import io.github.krosstack.kscope.engine.ScanEngine
import io.github.krosstack.kscope.engine.WorkspaceConfig
import io.github.krosstack.kscope.service.analysis.SampleWorkspace
import io.github.krosstack.kscope.spi.graph.GraphStore
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class AndroidSynthesisRecoveryTest {
    @Test
    fun `restoring identical layout bytes retains the other binding classes after a current owner read failure`() {
        assertTrue(
            checkRecovery(
                "kscope.android.view-binding",
                "app/src/main/res/layout/activity_main.xml",
                listOf("android-viewbinding/sample/viewdroid/app/databinding/ViewBadgeBinding.java"),
            ),
        )
    }

    @Test
    fun `restoring identical resource bytes retains R sources after a current owner read failure`() {
        assertTrue(checkRecovery("kscope.android.r-class", "app/src/main/res/values/strings.xml", rSources))
    }

    @Test
    fun `restoring identical properties bytes retains R sources after a current owner read failure`() {
        assertTrue(checkRecovery("kscope.android.r-class", "gradle.properties", rSources))
    }

    private fun checkRecovery(id: String, unreadablePath: String, retained: List<String>): Boolean =
        SampleWorkspace("viewdroid").use { sample ->
            prepare(sample)
            val current = AndroidCapabilities.synthesizers().single {
                it.descriptor.producer.id == id
            }
            val synthesizer = ReadFailureSynthesizer(current, unreadablePath)
            val consumer = SyntheticSourceRecorder()
            val config = WorkspaceConfig(sample.root)
            ScanEngine(RecoveryCapabilities.registry(synthesizer, consumer), config).use { engine ->
                engine.update()
                assertEquals(initialSources(id), consumer.paths)
                val store = engine.graph() as GraphStore
                val before = store.batches().filter { it.producer == synthesizer.descriptor.producer }
                val sources = consumer.sources
                if (id == "kscope.android.r-class") {
                    assertTrue(sources.first { it.virtualPath == rSources.first() }.text.contains("library_title"))
                }
                val hashes = engine.graph().artifacts().associate { it.ref to it.contentHash }
                Files.delete(config.indexDirectory.resolve("synthetic-sources.json"))
                synthesizer.unreadable = true
                val failed = engine.update()
                SynthesisRecoveryAssertions.reported(failed, unreadablePath)
                assertTrue(failed.failedUnits.any { it.producer == synthesizer.descriptor.producer })
                assertTrue(consumer.paths.containsAll(retained))
                SynthesisRecoveryAssertions.retained(engine, before, unreadablePath)
                SynthesisRecoveryAssertions.incompleteCache(config)
                synthesizer.unreadable = false
                assertTrue(engine.update().failedUnits.isEmpty())
                assertEquals(hashes, engine.graph().artifacts().associate { it.ref to it.contentHash })
                assertEquals(3, synthesizer.calls)
                assertEquals(initialSources(id), consumer.paths)
                assertEquals(sources, consumer.sources)
                engine.update(verify = true).verify?.matches == true
            }
        }

    private fun prepare(sample: SampleWorkspace) {
        sample.write("app/src/main/res/layout/view_badge.xml", "<TextView />\n")
        sample.write(
            "lib/src/main/res/values/strings.xml",
            "<resources><string name=\"library_title\">Lib</string></resources>\n",
        )
        sample.write("gradle.properties", "android.nonTransitiveRClass=false\n")
    }

    private fun initialSources(id: String): List<String> = if (id == "kscope.android.r-class") {
        rSources
    } else {
        listOf(
            "android-viewbinding/sample/viewdroid/app/databinding/ActivityMainBinding.java",
            "android-viewbinding/sample/viewdroid/app/databinding/ViewBadgeBinding.java",
        )
    }

    private companion object {
        val rSources = listOf("android-r/sample/viewdroid/app/R.java", "android-r/sample/viewdroid/lib/R.java")
    }
}
