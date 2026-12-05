package io.github.krosstack.kscope.engine.discovery

import io.github.krosstack.kscope.engine.hashing.sha256
import io.github.krosstack.kscope.engine.hashing.toHex
import io.github.krosstack.kscope.model.ContentHash
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path

/** Hashes a file and counts its lines in one pass. A final line without a terminator still counts. */
internal object ContentScanner {
    private const val BUFFER_BYTES = 64 * 1024

    fun scan(file: Path): ContentResult = try {
        ContentResult.Read(read(file))
    } catch (failure: IOException) {
        ContentResult.Unreadable(failure.message ?: failure.javaClass.simpleName)
    }

    private fun read(file: Path): FileContent {
        val digest = sha256()
        val buffer = ByteArray(BUFFER_BYTES)
        val lines = StreamingLineCounter()
        var size = 0L
        Files.newInputStream(file).use { input ->
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                digest.update(buffer, 0, count)
                lines.accept(buffer, count)
                size += count
            }
        }
        return FileContent(ContentHash(digest.digest().toHex()), size, lines.count())
    }

    class FileContent(val hash: ContentHash, val sizeBytes: Long, val lineCount: Int)
}
