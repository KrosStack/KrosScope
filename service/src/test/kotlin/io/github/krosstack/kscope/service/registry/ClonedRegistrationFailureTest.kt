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
import kotlin.test.assertIs
import kotlin.test.assertSame
import kotlin.test.assertTrue

class ClonedRegistrationFailureTest {
    @TempDir
    lateinit var root: Path

    @Test
    @EnabledOnOs(OS.WINDOWS)
    fun `a locked clone preserves the refusal and names the directory to delete before retrying`() {
        val clone = Files.createDirectory(root.resolve("clone"))
        val file = Files.writeString(clone.resolve("held.txt"), "keep")
        FileChannel.open(file, StandardOpenOption.READ, ExtendedOpenOption.NOSHARE_DELETE).use {
            assertCleanupRefusal(clone)
            assertTrue(Files.exists(file))
            val retry = RepositoryClone("unused-git").clone("file:///unused", null, clone)
            assertIs<RepositoryClone.Result.Failed>(retry)
            assertEquals(RegistrationOutcome.Reason.DIRECTORY_EXISTS, retry.outcome.reason)
        }
        ClonedTree.delete(clone)
        assertTrue(Files.notExists(clone))
    }

    @Test
    @EnabledOnOs(OS.LINUX, OS.MAC)
    fun `a permission failure preserves the refusal and names the directory to delete before retrying`() {
        val clone = Files.createDirectory(root.resolve("clone"))
        val file = Files.writeString(clone.resolve("held.txt"), "keep")
        val permissions = Files.getPosixFilePermissions(clone)
        try {
            Files.setPosixFilePermissions(clone, PosixFilePermissions.fromString("r-x------"))
            assumeFalse(Files.isWritable(clone))

            assertCleanupRefusal(clone)
            assertTrue(Files.exists(file))
        } finally {
            Files.setPosixFilePermissions(clone, permissions)
        }
        ClonedTree.delete(clone)
        assertTrue(Files.notExists(clone))
    }

    @Test
    @EnabledOnOs(OS.LINUX, OS.MAC)
    fun `a clone whose existence cannot be checked reports incomplete cleanup`() {
        val parent = Files.createDirectory(root.resolve("inaccessible"))
        val clone = Files.createDirectory(parent.resolve("clone"))
        val permissions = Files.getPosixFilePermissions(parent)
        try {
            Files.setPosixFilePermissions(parent, PosixFilePermissions.fromString("---------"))
            assumeFalse(Files.exists(clone) || Files.notExists(clone))

            assertCleanupRefusal(clone)
        } finally {
            Files.setPosixFilePermissions(parent, permissions)
        }
        ClonedTree.delete(clone)
        assertTrue(Files.notExists(clone))
    }

    @Test
    @EnabledOnOs(OS.WINDOWS)
    fun `a cleanup failure stays suppressed on the original registration exception`() {
        val clone = Files.createDirectory(root.resolve("clone"))
        val file = Files.writeString(clone.resolve("held.txt"), "keep")
        val failure = IOException("registry write failed")
        FileChannel.open(file, StandardOpenOption.READ, ExtendedOpenOption.NOSHARE_DELETE).use {
            val thrown = assertFailsWith<IOException> {
                ClonedRegistration(clone).use { checkout -> checkout.register { throw failure } }
            }

            assertSame(failure, thrown)
            val cleanup = assertIs<IOException>(thrown.suppressed.single())
            assertTrue(clone.toString() in cleanup.message.orEmpty())
        }
        ClonedTree.delete(clone)
        assertTrue(Files.notExists(clone))
    }

    private fun assertCleanupRefusal(clone: Path) {
        val refusal = RegistrationOutcome.Refused(RegistrationOutcome.Reason.NAME_TAKEN, "name taken")

        val result = ClonedRegistration(clone).use { checkout -> checkout.register { refusal } }

        assertIs<RegistrationOutcome.Refused>(result)
        assertEquals(refusal.reason, result.reason)
        assertTrue(result.message.startsWith(refusal.message), result.message)
        assertTrue(clone.toString() in result.message, result.message)
        assertTrue("could not be completely removed" in result.message, result.message)
        assertTrue("Delete" in result.message && "before the next attempt" in result.message, result.message)
    }
}
