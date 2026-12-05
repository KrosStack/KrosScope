package io.github.krosstack.kscope.service.semantic.cache

import io.github.krosstack.kscope.model.ArtifactRef
import io.github.krosstack.kscope.model.NodeRef
import io.github.krosstack.kscope.model.RepoPath
import io.github.krosstack.kscope.model.RepositoryId
import io.github.krosstack.kscope.semantic.chunk.Chunk
import io.github.krosstack.kscope.semantic.chunk.ChunkKind
import io.github.krosstack.kscope.service.semantic.SemanticChunkCache
import io.github.krosstack.kscope.spi.embedding.ModelIdentity
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals

class DamagedChunkCacheTest {
    @TempDir
    lateinit var root: Path

    private val identity = ModelIdentity("a", "1", 2, "int8", 1)
    private val ref = ArtifactRef(RepositoryId("repo"), RepoPath("A.kt"))
    private val key = "a".repeat(64)

    @Test
    fun `invalid deserialized artifact paths are cache misses`() {
        val file = writeCache()
        Files.writeString(file, Files.readString(file).replace("A.kt", "../A.kt"))

        assertEquals(emptyMap(), SemanticChunkCache(file).read(identity))
    }

    @Test
    fun `short hexadecimal keys are cache misses`() {
        val file = writeCache()
        Files.writeString(file, Files.readString(file).replace(key, key.dropLast(1)))

        assertEquals(emptyMap(), SemanticChunkCache(file).read(identity))
    }

    @Test
    fun `non hexadecimal keys are cache misses`() {
        val file = writeCache()
        Files.writeString(file, Files.readString(file).replace(key, "g".repeat(64)))

        assertEquals(emptyMap(), SemanticChunkCache(file).read(identity))
    }

    private fun writeCache(): Path {
        val file = root.resolve("embeddings-chunks.json")
        val chunk = Chunk(key, ChunkKind.FILE, "", listOf(NodeRef.OfArtifact(ref)), ref)
        val record = SemanticChunkCache.ArtifactKeys.of(ref, "b".repeat(64), "c".repeat(64), listOf(chunk))
        SemanticChunkCache(file).write(identity, listOf(record))
        assertEquals(mapOf(ref to record), SemanticChunkCache(file).read(identity))
        return file
    }
}
