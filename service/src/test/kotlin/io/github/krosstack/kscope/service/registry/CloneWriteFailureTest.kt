package io.github.krosstack.kscope.service.registry

import io.github.krosstack.kscope.service.TestGit
import org.junit.jupiter.api.Assumptions.assumeTrue
import org.junit.jupiter.api.io.TempDir
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class CloneWriteFailureTest {
    @TempDir
    lateinit var root: Path

    @Test
    fun `a successful clone is removed when registering it throws an IO failure`() {
        assumeTrue(TestGit.available())
        val workspace = Files.createDirectory(root.resolve("workspace"))
        val origin = repository()
        val home = Files.createDirectory(root.resolve("home"))
        val registry = RepositoryRegistry(home.resolve(RepositoryRegistry.FILE_NAME))
        val target = root.resolve("clone")
        val git = gitThatBlocksRegistry(home.resolve("workspaces.lock"))
        val registration = RepositoryRegistration(workspace, registry, git)

        assertFailsWith<IOException> {
            registration.add(origin.toUri().toString(), "kit", directory = target)
        }

        assertEquals(false, Files.exists(target))
        assertEquals(emptyList(), registration.list())
        assertEquals(true, Files.exists(origin.resolve("README.md")))
    }

    private fun repository(): Path {
        val origin = Files.createDirectory(root.resolve("origin"))
        Files.writeString(origin.resolve("README.md"), "source\n")
        TestGit.run(origin, listOf("init", "-q"))
        TestGit.run(origin, listOf("add", "-A"))
        TestGit.run(origin, listOf("commit", "-q", "-m", "initial"))
        return origin
    }

    private fun gitThatBlocksRegistry(lock: Path): String {
        val windows = System.getProperty("os.name").startsWith("Windows")
        val script = root.resolve(if (windows) "blocking-git.cmd" else "blocking-git.sh")
        val lines = if (windows) {
            listOf(
                "@echo off",
                "git %*",
                "if errorlevel 1 exit /b %errorlevel%",
                "if not \"%1\"==\"clone\" exit /b 0",
                "mkdir \"$lock\"",
            )
        } else {
            listOf(
                "#!/bin/sh",
                "git \"\$@\" || exit \$?",
                "[ \"\$1\" = clone ] || exit 0",
                "mkdir '$lock'",
            )
        }
        Files.writeString(script, lines.joinToString("\n", postfix = "\n"))
        script.toFile().setExecutable(true)
        return script.toString()
    }
}
