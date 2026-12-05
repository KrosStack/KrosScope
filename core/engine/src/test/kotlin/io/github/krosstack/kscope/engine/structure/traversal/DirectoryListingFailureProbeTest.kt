package io.github.krosstack.kscope.engine.structure.traversal

import io.github.krosstack.kscope.engine.structure.StructureScanner
import io.github.krosstack.kscope.engine.structure.StructureWorkspace
import org.junit.jupiter.api.Assumptions.assumeTrue
import java.nio.file.AccessDeniedException
import java.nio.file.Files
import java.nio.file.attribute.AclEntry
import java.nio.file.attribute.AclEntryPermission
import java.nio.file.attribute.AclEntryType
import java.nio.file.attribute.AclFileAttributeView
import java.nio.file.attribute.BasicFileAttributes
import java.nio.file.attribute.PosixFilePermission
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class DirectoryListingFailureProbeTest {
    @Test
    fun `denying directory listing through an ACL truncates inspection`() {
        StructureWorkspace().use { workspace ->
            workspace.file("settings.gradle.kts")
            workspace.file("locked/nested/settings.gradle.kts")
            val locked = workspace.root.resolve("locked")
            val available = Files.getFileAttributeView(locked, AclFileAttributeView::class.java)
            assumeTrue(available != null)
            val view = checkNotNull(available)
            val original = view.acl
            val denied = AclEntry.newBuilder().setType(AclEntryType.DENY).setPrincipal(Files.getOwner(locked))
                .setPermissions(AclEntryPermission.LIST_DIRECTORY).build()
            try {
                view.acl = listOf(denied) + original
                assertEquals(true, Files.readAttributes(locked, BasicFileAttributes::class.java).isDirectory)
                assertFailsWith<AccessDeniedException> { Files.newDirectoryStream(locked).use { it.toList() } }

                val findings = StructureScanner(4).scan(workspace.root)

                assertEquals(listOf("."), findings.builds.map { it.directory })
                assertEquals(true, findings.truncated)
            } finally {
                view.acl = original
            }
        }
    }

    @Test
    fun `a directory whose metadata is readable but listing fails truncates inspection`() {
        StructureWorkspace().use { workspace ->
            assumeTrue(Files.getFileStore(workspace.root).supportsFileAttributeView("posix"))
            workspace.file("settings.gradle.kts")
            workspace.file("locked/nested/settings.gradle.kts")
            val locked = workspace.root.resolve("locked")
            val original = Files.getPosixFilePermissions(locked)
            try {
                Files.setPosixFilePermissions(locked, setOf(PosixFilePermission.OWNER_EXECUTE))
                assumeTrue(!Files.isReadable(locked), "this process bypasses directory permissions")
                assertEquals(true, Files.readAttributes(locked, BasicFileAttributes::class.java).isDirectory)
                assertFailsWith<AccessDeniedException> { Files.newDirectoryStream(locked).use { it.toList() } }

                val findings = StructureScanner(4).scan(workspace.root)

                assertEquals(listOf("."), findings.builds.map { it.directory })
                assertEquals(true, findings.truncated)
            } finally {
                Files.setPosixFilePermissions(locked, original)
            }
        }
    }
}
