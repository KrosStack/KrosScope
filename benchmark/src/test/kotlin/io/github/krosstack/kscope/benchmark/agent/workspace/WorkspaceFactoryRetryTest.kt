package io.github.krosstack.kscope.benchmark.agent.workspace

import io.github.krosstack.kscope.benchmark.TemporaryRepositoryTest
import io.github.krosstack.kscope.benchmark.TestGit
import java.io.IOException
import java.nio.file.AccessDeniedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertSame

class WorkspaceFactoryRetryTest : TemporaryRepositoryTest("kscope-workspace-retry-test") {
    private val git = TestGit.cli()
    private val repository = base.resolve("repo")
    private val source = repository.resolve("sub")
    private val target = base.resolve("copy")

    @Test
    fun `creation succeeds after two access denied failures`() {
        createSourceRepository()
        var attempts = 0
        val pauses = mutableListOf<Long>()
        val factory = WorkspaceFactory(
            git,
            move = { from, to ->
                assertEquals(base.resolve("copy.checkout/sub"), from)
                assertEquals(target, to)
                attempts++
                if (attempts <= 2) throw AccessDeniedException(from.toString())
                Files.move(from, to, StandardCopyOption.ATOMIC_MOVE)
            },
            pause = { pauses.add(it) },
        )

        val workspace = factory.create(source, target)

        assertEquals(3, attempts)
        assertEquals(listOf(250L, 250L), pauses)
        assertEquals(target.toRealPath(), workspace.root)
        assertEquals(setOf("App.kt"), workspace.baseFiles())
        assertEquals("class App\n", Files.readString(workspace.root.resolve("App.kt")))
        assertEquals("1", git.output(workspace.root, "rev-list", "--count", "HEAD").trim())
        assertFalse(Files.exists(base.resolve("copy.checkout")))
    }

    @Test
    fun `creation rethrows the last access denied failure after twenty attempts`() {
        createSourceRepository()
        val failures = mutableListOf<AccessDeniedException>()
        val pauses = mutableListOf<Long>()
        val factory = WorkspaceFactory(
            git,
            move = { from, _ ->
                val failure = AccessDeniedException(from.toString(), null, "attempt ${failures.size + 1}")
                failures.add(failure)
                throw failure
            },
            pause = { pauses.add(it) },
        )

        val failure = assertFailsWith<AccessDeniedException> { factory.create(source, target) }

        assertEquals(20, failures.size)
        assertSame(failures.last(), failure)
        assertEquals(List(19) { 250L }, pauses)
        assertFalse(Files.exists(target))
        assertFalse(Files.exists(base.resolve("copy.checkout")))
    }

    @Test
    fun `creation does not retry other move failures`() {
        createSourceRepository()
        var attempts = 0
        val pauses = mutableListOf<Long>()
        val expected = IOException("move failed")
        val factory = WorkspaceFactory(
            git,
            move = { _, _ ->
                attempts++
                throw expected
            },
            pause = { pauses.add(it) },
        )

        val failure = assertFailsWith<IOException> { factory.create(source, target) }

        assertSame(expected, failure)
        assertEquals(1, attempts)
        assertEquals(emptyList(), pauses)
    }

    private fun createSourceRepository() {
        Files.createDirectories(source)
        git.output(repository, "init", "-q")
        Files.writeString(source.resolve("App.kt"), "class App\n")
        git.output(repository, "add", "-A")
    }
}
