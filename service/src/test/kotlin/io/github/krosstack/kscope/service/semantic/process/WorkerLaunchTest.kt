package io.github.krosstack.kscope.service.semantic.process

import org.junit.jupiter.api.io.TempDir
import java.io.IOException
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.nio.file.Path
import java.nio.file.attribute.BasicFileAttributes
import java.nio.file.attribute.FileTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class WorkerLaunchTest {
    @Test
    fun `a crash log disappearing before its timestamp is read does not prevent retention`(@TempDir root: Path) {
        val vanished = root.resolve("hs_err_pid0.log")
        repeat(8) { index ->
            val log = Files.writeString(root.resolve("hs_err_pid$index.log"), "crash")
            Files.setLastModifiedTime(log, FileTime.fromMillis(index.toLong()))
        }
        WorkerLaunch.prune(root) { path ->
            if (path == vanished) Files.delete(path)
            Files.readAttributes(path, BasicFileAttributes::class.java, NOFOLLOW_LINKS)
        }
        val retained = Files.list(root).use { entries -> entries.map { it.fileName.toString() }.toList().toSet() }
        assertEquals((3..7).map { "hs_err_pid$it.log" }.toSet(), retained)
    }

    @Test
    fun `retention reads each crash log timestamp once before sorting`(@TempDir root: Path) {
        val reads = mutableMapOf<Path, Int>()
        repeat(8) { index ->
            val log = Files.writeString(root.resolve("hs_err_pid$index.log"), "crash")
            Files.setLastModifiedTime(log, FileTime.fromMillis(index.toLong()))
        }
        WorkerLaunch.prune(root) { path ->
            reads[path] = reads.getOrDefault(path, 0) + 1
            Files.readAttributes(path, BasicFileAttributes::class.java, NOFOLLOW_LINKS)
        }
        assertEquals(8, reads.size)
        assertTrue(reads.values.all { it == 1 })
        assertEquals(5L, Files.list(root).use { it.count() })
    }

    @Test
    fun `an unreadable crash log does not prevent pruning or building a launch`(@TempDir root: Path) {
        val log = Files.writeString(root.resolve("hs_err_pid0.log"), "crash")
        val builder = WorkerLaunch.builder(listOf("java", "Main"), root) { throw IOException("Crash log locked") }
        assertTrue(Files.exists(log))
        assertEquals("java", builder.command().first())
    }

    @Test
    fun `worker launch keeps crash logs and working directory inside service data`(@TempDir root: Path) {
        val builder = WorkerLaunch.builder(listOf("java", "-cp", "absolute classpath", "Main"), root)
        assertEquals(root.toAbsolutePath().toFile(), builder.directory())
        assertEquals("-XX:ErrorFile=${root.toAbsolutePath().resolve("hs_err_pid%p.log")}", builder.command()[1])
        assertTrue(Files.isDirectory(root))
    }

    @Test
    fun `retention keeps only five newest crash logs and preserves unrelated files`(@TempDir root: Path) {
        repeat(12) { index ->
            val log = Files.writeString(root.resolve("hs_err_pid$index.log"), "crash")
            Files.setLastModifiedTime(log, java.nio.file.attribute.FileTime.fromMillis(index.toLong()))
        }
        Files.writeString(root.resolve("service.log"), "keep")
        WorkerLaunch.prune(root)
        val logs = Files.list(root).use { it.map { file -> file.fileName.toString() }.sorted().toList() }
        assertEquals(
            setOf(
                "hs_err_pid7.log",
                "hs_err_pid8.log",
                "hs_err_pid9.log",
                "hs_err_pid10.log",
                "hs_err_pid11.log",
                "service.log",
            ),
            logs.toSet(),
        )
    }
}
