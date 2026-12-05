package io.github.krosstack.kscope.service.analysis.android

import io.github.krosstack.kscope.analyzer.compose.ComposeCapabilities
import io.github.krosstack.kscope.engine.ScanEngine
import io.github.krosstack.kscope.engine.WorkspaceConfig
import io.github.krosstack.kscope.engine.build.StructuralBuildModelProvider
import io.github.krosstack.kscope.model.ProducerRef
import io.github.krosstack.kscope.service.analysis.SampleWorkspace
import io.github.krosstack.kscope.spi.BuildModelProvider
import io.github.krosstack.kscope.spi.BuildModelRequest
import io.github.krosstack.kscope.spi.BuildModelResult
import io.github.krosstack.kscope.spi.graph.GraphStore
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ComposeSynthesisRecoveryTest {
    private val sample = SampleWorkspace("cmp")
    private val synthesizer = ReadFailureSynthesizer(
        ComposeCapabilities.synthesizers().single { it.descriptor.producer.id == "kscope.compose.res" },
        UNREADABLE_PATH,
    )
    private val consumer = SyntheticSourceRecorder()
    private val config = WorkspaceConfig(sample.root)
    private val registry = RecoveryCapabilities.registry(
        synthesizer,
        consumer,
        detectors = ComposeCapabilities.detectors(),
        buildModelProvider = modelProvider(),
    )

    init {
        sample.write(
            "ui/src/commonMain/composeResources/values/badges.xml",
            "<resources><string name=\"badge_label\">Badge</string></resources>\n",
        )
    }

    @AfterTest
    fun cleanUp() {
        sample.close()
    }

    @Test
    fun `a read failure and the same bytes restored keep the resource class of the module`() {
        val bytes = Files.readAllBytes(sample.root.resolve(UNREADABLE_PATH))
        ScanEngine(registry, config).use { engine ->
            engine.update()
            assertEquals(listOf(EXTRAS_SOURCE, UI_SOURCE), consumer.paths)
            val store = engine.graph() as GraphStore
            val units = store.units().filter { it.producer == synthesizer.descriptor.producer }
            val sources = consumer.sources
            val facts = store.batches().filter { it.producer == synthesizer.descriptor.producer }
            val hashes = engine.graph().artifacts().associate { it.ref to it.contentHash }
            Files.delete(config.indexDirectory.resolve("synthetic-sources.json"))
            synthesizer.unreadable = true
            val failed = engine.update()
            SynthesisRecoveryAssertions.reported(failed, UNREADABLE_PATH)
            assertTrue(failed.failedUnits.any { it.producer == synthesizer.descriptor.producer })
            assertEquals(listOf(EXTRAS_SOURCE, UI_SOURCE), consumer.paths)
            SynthesisRecoveryAssertions.retained(engine, facts, UNREADABLE_PATH)
            SynthesisRecoveryAssertions.incompleteCache(config)
            assertEquals(listOf(UNREADABLE_PATH), synthesizer.failedReads.map { it.path.value })
            synthesizer.unreadable = false
            assertContentEquals(bytes, Files.readAllBytes(sample.root.resolve(UNREADABLE_PATH)))
            assertTrue(engine.update().failedUnits.isEmpty())
            assertEquals(hashes, engine.graph().artifacts().associate { it.ref to it.contentHash })
            assertEquals(units, store.units().filter { it.producer == synthesizer.descriptor.producer })
            assertEquals(listOf(EXTRAS_SOURCE, UI_SOURCE), consumer.paths)
            assertEquals(3, synthesizer.calls)
            assertEquals(sources, consumer.sources)
            assertTrue(engine.update(verify = true).verify?.matches == true)
        }
    }

    private fun modelProvider() = object : BuildModelProvider {
        override val producer = ProducerRef("test.compose-model", "1")
        override val requiresTrust = false

        override fun provide(request: BuildModelRequest): BuildModelResult {
            val result = StructuralBuildModelProvider().provide(request) as BuildModelResult.Provided
            val modules = result.model.modules.map { module ->
                when (module.path) {
                    ":ui" -> module.copy(
                        plugins = listOf("org.jetbrains.compose"),
                        attributes = mapOf(
                            "compose.resources.packageOfResClass" to "sample.cmp.resources",
                            "compose.resources.publicResClass" to "true",
                        ),
                    )

                    ":extras" -> module.copy(
                        plugins = listOf("org.jetbrains.compose"),
                        attributes = mapOf("compose.resources.group" to "cmp"),
                    )

                    else -> module
                }
            }
            return result.copy(model = result.model.copy(modules = modules))
        }
    }

    private companion object {
        const val UNREADABLE_PATH = "ui/src/commonMain/composeResources/values/strings.xml"
        const val UI_SOURCE = "compose-res/sample/cmp/resources/Res.kt"
        const val EXTRAS_SOURCE = "compose-res/cmp/extras/generated/resources/Res.kt"
    }
}
