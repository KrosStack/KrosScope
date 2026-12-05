package io.github.krosstack.kscope.service.semantic.cache

import io.github.krosstack.kscope.retrieval.SemanticState
import io.github.krosstack.kscope.service.semantic.FakeSemanticComponents
import io.github.krosstack.kscope.service.semantic.SemanticChunkCache
import io.github.krosstack.kscope.service.semantic.SemanticIndexingMode
import io.github.krosstack.kscope.service.semantic.SemanticTestWorkspace
import io.github.krosstack.kscope.service.semantic.semanticStatus
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals

class DamagedInventoryScanTest {
    @TempDir
    lateinit var root: Path

    @Test
    fun `an unchanged scan rebuilds a cache with invalid artifact paths`() {
        assertRepaired { text, _ -> text.replace(SemanticTestWorkspace.LIB, "../A.kt") }
    }

    @Test
    fun `an unchanged scan rebuilds a cache with a shortened chunk key`() {
        assertRepaired { text, key -> text.replace(key, key.dropLast(1)) }
    }

    private fun assertRepaired(damage: (String, String) -> String) {
        val workspace = root.resolve("workspace")
        SemanticTestWorkspace.create(workspace)
        val components = FakeSemanticComponents(root.resolve("components"))
        SemanticTestWorkspace.open(workspace, components, SemanticIndexingMode.FOREGROUND).use { scope ->
            scope.scan()
            val file = workspace.resolve(".kscope/embeddings-chunks.json")
            val original = Files.readString(file)
            val chunks = SemanticChunkCache(file).read(components.provider.identity).values.flatMap { it.chunks }
            Files.writeString(file, damage(original, chunks.first().key))

            scope.scan()

            assertEquals(SemanticState.USED, scope.semanticStatus().state)
            assertEquals(original, Files.readString(file))
        }
    }
}
