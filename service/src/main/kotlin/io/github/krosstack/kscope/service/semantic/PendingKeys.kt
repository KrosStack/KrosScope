package io.github.krosstack.kscope.service.semantic

import io.github.krosstack.kscope.model.Artifact
import io.github.krosstack.kscope.semantic.chunk.Chunk
import io.github.krosstack.kscope.semantic.chunk.ChunkCursor

internal class PendingKeys(val artifact: Artifact, val symbolDigest: String, private val cursor: ChunkCursor?) {
    private val chunks = mutableListOf<Chunk>()

    val complete: Boolean get() = cursor == null || cursor.complete

    fun takeBatch(maxChunks: Int, maxBytes: Int) {
        cursor?.takeUnless { it.complete }?.let { open ->
            chunks += open.next(maxChunks, maxBytes).map { it.copy(text = "") }
        }
    }

    fun keys(): SemanticChunkCache.ArtifactKeys = SemanticChunkCache.ArtifactKeys.of(
        artifact.ref,
        artifact.contentHash.value,
        symbolDigest,
        chunks,
        artifact.generated != null,
    )
}
