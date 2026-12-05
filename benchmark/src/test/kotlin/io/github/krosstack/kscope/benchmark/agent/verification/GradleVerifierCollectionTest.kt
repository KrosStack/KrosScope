package io.github.krosstack.kscope.benchmark.agent.verification

import io.github.krosstack.kscope.benchmark.agent.AgentRunnerFixture
import io.github.krosstack.kscope.benchmark.agent.launch.isWindows
import io.github.krosstack.kscope.benchmark.agent.workspace.Workspace
import java.nio.file.Files
import java.nio.file.Path
import java.time.Duration
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

internal class GradleVerifierCollectionTest : AgentRunnerFixture() {
    @Test
    fun `task wrappers are explicitly resolved even when the workspace root is relative`() {
        val task = prepare()
        wrapper()
        results("<testsuite><testcase classname=\"p.GreetingTest\" name=\"says\"/></testsuite>")
        val logs = Files.createDirectories(base.resolve("logs"))
        val relative = Path.of("").toAbsolutePath().relativize(source)

        val result = GradleVerifier().verify(task, Workspace(relative, git), logs, Duration.ofSeconds(30))

        assertNull(result.failure)
        assertEquals(true, result.passed)
        assertTrue(Files.readString(logs.resolve("gradle.log")).contains("fixture wrapper"))
    }

    @Test
    fun `malformed collected results have no verdict despite a successful wrapper exit`() {
        val task = prepare()
        wrapper()
        results("<testsuite><testcase")
        val logs = Files.createDirectories(base.resolve("logs"))

        val result = GradleVerifier().verify(task, Workspace(source, git), logs, Duration.ofSeconds(30))

        assertEquals(0, result.gradleExitCode)
        assertNull(result.passed)
        assertTrue(assertNotNull(result.failure).detail.orEmpty().contains("COLLECT_OUTPUT"))
    }

    private fun wrapper() {
        val file = source.resolve(if (isWindows()) "gradlew.bat" else "gradlew")
        val content = if (isWindows()) {
            "@echo off\r\necho fixture wrapper\r\nexit /b 0\r\n"
        } else {
            "#!/bin/sh\nprintf 'fixture wrapper\\n'\n"
        }
        Files.writeString(file, content)
        assertTrue(file.toFile().setExecutable(true))
    }

    private fun results(content: String) {
        val directory = Files.createDirectories(source.resolve("build/test-results/test"))
        Files.writeString(directory.resolve("TEST-greeting.xml"), content)
    }
}
