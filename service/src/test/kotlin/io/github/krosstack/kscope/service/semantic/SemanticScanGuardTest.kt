package io.github.krosstack.kscope.service.semantic

import org.junit.jupiter.api.io.TempDir
import java.nio.channels.FileChannel
import java.nio.channels.OverlappingFileLockException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardOpenOption
import kotlin.test.Test
import kotlin.test.assertFailsWith

class SemanticScanGuardTest {
    @TempDir
    lateinit var root: Path

    @Test
    fun `the first scan of a directory that does not exist yet holds the file lock`() {
        val directory = root.resolve("index")
        val guard = SemanticScanGuard(directory) { Files.createDirectories(directory) }

        guard.exclusively {
            FileChannel.open(directory.resolve("semantic-scan.lock"), StandardOpenOption.WRITE).use { channel ->
                assertFailsWith<OverlappingFileLockException> { channel.tryLock() }
            }
        }
    }
}
