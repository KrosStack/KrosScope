package io.github.krosstack.kscope.service.registry

import com.sun.nio.file.ExtendedOpenOption
import org.junit.jupiter.api.Assumptions.assumeFalse
import org.junit.jupiter.api.condition.EnabledOnOs
import org.junit.jupiter.api.condition.OS
import org.junit.jupiter.api.io.TempDir
import java.io.IOException
import java.nio.channels.FileChannel
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardOpenOption
import java.nio.file.attribute.PosixFilePermissions
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class ClonedTreeFailureTest {
    @TempDir
    lateinit var root: Path

    @Test
    @EnabledOnOs(OS.WINDOWS)
    fun `a file held without delete sharing exposes incomplete clone cleanup`() {
        val clone = Files.createDirectory(root.resolve("clone"))
        val file = Files.writeString(clone.resolve("held.txt"), "keep")
        FileChannel.open(file, StandardOpenOption.READ, ExtendedOpenOption.NOSHARE_DELETE).use {
            assertFailsWith<IOException> { ClonedTree.delete(clone) }
            assertEquals(true, Files.exists(file))
        }
        ClonedTree.delete(clone)
    }

    @Test
    @EnabledOnOs(OS.LINUX, OS.MAC)
    fun `a directory without delete permission exposes incomplete clone cleanup`() {
        val clone = Files.createDirectory(root.resolve("clone"))
        val file = Files.writeString(clone.resolve("held.txt"), "keep")
        val permissions = Files.getPosixFilePermissions(clone)
        try {
            Files.setPosixFilePermissions(clone, PosixFilePermissions.fromString("r-x------"))
            assumeFalse(Files.isWritable(clone))

            assertFailsWith<IOException> { ClonedTree.delete(clone) }
            assertEquals(true, Files.exists(file))
        } finally {
            Files.setPosixFilePermissions(clone, permissions)
        }
        ClonedTree.delete(clone)
    }
}
