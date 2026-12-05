package io.github.krosstack.kscope.service.analysis.resources

import io.github.krosstack.kscope.analyzer.android.AndroidCapabilities
import io.github.krosstack.kscope.analyzer.compose.ComposeCapabilities
import io.github.krosstack.kscope.engine.CoreCapabilities
import io.github.krosstack.kscope.engine.ScanEngine
import io.github.krosstack.kscope.engine.WorkspaceConfig
import io.github.krosstack.kscope.model.Fact
import io.github.krosstack.kscope.model.Symbol
import io.github.krosstack.kscope.model.TextRange
import io.github.krosstack.kscope.spi.CapabilityRegistry
import io.github.krosstack.kscope.spi.FactProducer
import io.github.krosstack.kscope.spi.FactSink
import io.github.krosstack.kscope.spi.ProduceRequest
import io.github.krosstack.kscope.spi.graph.GraphStore
import io.github.krosstack.kscope.spi.graph.SymbolQuery
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

private val staleRange = TextRange(1, 1, 4, 1)

class ResourceLineCountRefreshTest {
    @Test
    fun `one scan refreshes unchanged Android binary resource ranges`(@TempDir directory: Path) {
        val producer = AndroidCapabilities.producers().single {
            it.descriptor.producer.id == "kscope.android.resources"
        }
        verifyRefresh(producer, "0.2.0", directory, "src/main/res", TextRange(1, 1, 3, 1))
    }

    @Test
    fun `one scan refreshes unchanged Compose binary resource ranges`(@TempDir directory: Path) {
        val producer = ComposeCapabilities.producers().single()
        verifyRefresh(producer, "0.1.0", directory, "src/commonMain/composeResources", TextRange(1, 1, 2, 1))
    }

    private fun verifyRefresh(
        producer: FactProducer,
        previousVersion: String,
        directory: Path,
        resourceRoot: String,
        currentRange: TextRange,
    ) {
        val root = Files.createDirectory(directory.resolve("workspace"))
        Files.writeString(root.resolve("settings.gradle.kts"), "rootProject.name = \"resources\"\n")
        Files.writeString(root.resolve("build.gradle.kts"), "")
        for (path in listOf("drawable/icon.png", "font/face.ttf")) {
            val file = root.resolve("$resourceRoot/$path")
            Files.createDirectories(file.parent)
            Files.write(file, byteArrayOf(0, 10, 65, 10))
        }
        val config = WorkspaceConfig(root, directory.resolve("index"))
        val previous = previousProducer(producer, previousVersion)
        ScanEngine(registry(previous), config).use { engine ->
            engine.update()
            assertRanges(engine, staleRange)
            assertEquals(0, engine.update().unitsProduced)
        }
        ScanEngine(registry(producer), config).use { engine ->
            val hashes = engine.graph().artifacts().associate { it.ref to it.contentHash }
            val report = engine.update()
            assertEquals(2, report.unitsProduced)
            assertEquals(2, report.unitsRemoved)
            assertEquals(hashes, engine.graph().artifacts().associate { it.ref to it.contentHash })
            assertRanges(engine, currentRange)
            val producers = (engine.graph() as GraphStore).units().map { it.producer }
            assertTrue(producer.descriptor.producer in producers)
            assertTrue(previous.descriptor.producer !in producers)
            assertEquals(0, engine.update().unitsProduced)
            assertTrue(assertNotNull(engine.update(verify = true).verify).matches)
        }
    }

    private fun assertRanges(engine: ScanEngine, range: TextRange) {
        val symbols = engine.graph().symbols(SymbolQuery(limit = Int.MAX_VALUE))
        assertEquals(2, symbols.size)
        symbols.forEach { assertEquals(range, assertNotNull(it.declaration).range) }
    }

    private fun previousProducer(current: FactProducer, version: String) = object : FactProducer {
        private val previous = current.descriptor.producer.copy(version = version)
        override val descriptor = current.descriptor.copy(producer = previous)

        override fun produce(request: ProduceRequest, sink: FactSink) {
            current.produce(request) { batch ->
                val facts = batch.facts.map { fact ->
                    if (fact is Fact.OfSymbol) fact.copy(value = staleDeclaration(fact.value)) else fact
                }
                sink.accept(batch.copy(producer = descriptor.producer, facts = facts))
            }
        }
    }

    private fun staleDeclaration(symbol: Symbol) =
        symbol.copy(declaration = symbol.declaration?.copy(range = staleRange))

    private fun registry(producer: FactProducer) = CapabilityRegistry(
        detectors = AndroidCapabilities.detectors() + ComposeCapabilities.detectors() + CoreCapabilities.detectors(),
        buildModelProviders = CoreCapabilities.buildModelProviders(),
        producers = listOf(producer),
    )
}
