package io.github.krosstack.kscope.service.semantic.recovery

import java.io.IOException
import java.nio.file.Files
import java.nio.file.NoSuchFileException
import java.nio.file.Path
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardCopyOption.REPLACE_EXISTING

internal object SemanticFailureFile {
    private const val FILE_NAME = "semantic-worker-status.txt"

    fun read(directory: Path): String? = try {
        Files.readString(directory.resolve(FILE_NAME))
    } catch (_: NoSuchFileException) {
        null
    } catch (failure: IOException) {
        "Semantic worker status unresolved: ${failure.message}"
    }

    fun write(directory: Path, notice: String?) {
        if (read(directory) == notice) return
        if (notice == null) {
            Files.deleteIfExists(directory.resolve(FILE_NAME))
        } else {
            Files.createDirectories(directory)
            val temporary = Files.createTempFile(directory, ".semantic-status-", ".tmp")
            try {
                Files.writeString(temporary, notice)
                Files.move(temporary, directory.resolve(FILE_NAME), ATOMIC_MOVE, REPLACE_EXISTING)
            } finally {
                Files.deleteIfExists(temporary)
            }
        }
    }
}
