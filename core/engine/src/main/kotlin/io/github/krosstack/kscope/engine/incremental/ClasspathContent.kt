package io.github.krosstack.kscope.engine.incremental

import io.github.krosstack.kscope.engine.hashing.digestOf
import io.github.krosstack.kscope.engine.hashing.sha256
import io.github.krosstack.kscope.engine.hashing.toHex
import java.io.IOException
import java.io.OutputStream
import java.io.UncheckedIOException
import java.nio.file.Files
import java.nio.file.InvalidPathException
import java.nio.file.Path
import java.security.DigestInputStream

/**
 * SHA-256 of every byte in a classpath file, or of the sorted relative names and content digests below a directory.
 * Each entry is read once per scan, including when its size and modification time are unchanged. Missing and
 * unreadable entries have distinct states. Content must remain stable while the scan reads it.
 */
internal class ClasspathContent {
    private val states = HashMap<String, String>()

    fun of(entry: String): String = states.getOrPut(entry) { stateOf(entry) }

    private fun stateOf(entry: String): String = try {
        stateOf(Path.of(entry))
    } catch (_: InvalidPathException) {
        ABSENT
    } catch (_: IOException) {
        UNREADABLE
    } catch (_: UncheckedIOException) {
        UNREADABLE
    }

    private fun stateOf(path: Path): String = when {
        Files.isRegularFile(path) -> fileState(path)
        Files.isDirectory(path) -> treeState(path)
        else -> ABSENT
    }

    private fun treeState(directory: Path): String = Files.walk(directory).use { paths ->
        val files = paths.filter { Files.isRegularFile(it) }.map { directory.relativize(it).joinToString("/") }
            .sorted().toList()
        digestOf(files.flatMap { listOf(it, fileState(directory.resolve(it))) })
    }

    private fun fileState(file: Path): String {
        val digest = sha256()
        DigestInputStream(Files.newInputStream(file), digest).use { it.transferTo(OutputStream.nullOutputStream()) }
        return digest.digest().toHex()
    }

    private companion object {
        const val ABSENT = "absent"
        const val UNREADABLE = "unreadable"
    }
}
