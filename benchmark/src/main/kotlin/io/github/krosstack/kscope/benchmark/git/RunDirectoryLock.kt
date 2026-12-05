package io.github.krosstack.kscope.benchmark.git

import java.nio.channels.FileChannel
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardOpenOption.CREATE
import java.nio.file.StandardOpenOption.WRITE

internal class RunDirectoryLock(private val directory: Path) {
    fun <T> locked(operation: () -> T): T {
        Files.createDirectories(directory)
        return FileChannel.open(directory.resolve(".run.lock"), CREATE, WRITE).use { channel ->
            channel.tryLock().use { lock ->
                checkNotNull(lock) { "The run directory is already in use." }
                operation()
            }
        }
    }
}
