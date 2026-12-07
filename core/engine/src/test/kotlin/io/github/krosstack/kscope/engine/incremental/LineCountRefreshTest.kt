package io.github.krosstack.kscope.engine.incremental

import io.github.krosstack.kscope.engine.ScanEngine
import io.github.krosstack.kscope.engine.TestWorkspace
import io.github.krosstack.kscope.engine.assertMatchesRebuild
import io.github.krosstack.kscope.engine.store
import io.github.krosstack.kscope.model.Fact
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class LineCountRefreshTest {
    @Test
    fun `one scan replaces legacy counts without changing file content`() {
        TestWorkspace().use { workspace ->
            workspace.write("binary", "first\n\u0000last\n")
            workspace.write("plain", "one\ntwo")
            Files.write(workspace.root.resolve("wide"), "\u010a\u0a00\nlast".toByteArray(Charsets.UTF_16))
            Files.write(workspace.root.resolve("mark"), byteArrayOf(0xff.toByte(), 0xfe.toByte()))
            val expected = mapOf("binary" to 0, "plain" to 2, "wide" to 2, "mark" to 0)
            workspace.engine().use { engine ->
                engine.update()
                seedLegacyCounts(engine, workspace.root)
                assertTrue(engine.graph().artifacts().any { it.lineCount != expected.getValue(it.ref.path.value) })
            }
            workspace.engine().use { engine ->
                val unchanged = engine.graph().artifacts().associate { it.ref to (it.contentHash to it.sizeBytes) }
                assertEquals(1, engine.update().unitsProduced)
                assertEquals(expected, engine.graph().artifacts().associate { it.ref.path.value to it.lineCount })
                val refreshed = engine.graph().artifacts().associate { it.ref to (it.contentHash to it.sizeBytes) }
                assertEquals(unchanged, refreshed)
                assertEquals(0, engine.update().unitsProduced)
                engine.assertMatchesRebuild()
            }
        }
    }

    private fun seedLegacyCounts(engine: ScanEngine, root: Path) {
        val batch = engine.store.batches().single { it.producer == DiscoveryUnit.producer }
        val legacyFacts = batch.facts.map { fact ->
            if (fact is Fact.OfArtifact) {
                val bytes = Files.readAllBytes(root.resolve(fact.value.ref.path.value))
                val tail = if (bytes.isNotEmpty() && bytes.last() != 10.toByte()) 1 else 0
                Fact.OfArtifact(fact.value.copy(lineCount = bytes.count { it == 10.toByte() } + tail))
            } else {
                fact
            }
        }
        engine.store.replace(
            batch.copy(inputFingerprint = factFingerprint(batch.producer, legacyFacts), facts = legacyFacts),
        )
    }
}
