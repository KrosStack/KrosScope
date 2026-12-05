package io.github.krosstack.kscope.service.freshness

import io.github.krosstack.kscope.service.TemporaryTree
import org.junit.jupiter.api.Assertions.assertTimeoutPreemptively
import org.junit.jupiter.api.function.ThrowingSupplier
import java.nio.file.Files
import java.nio.file.Path
import java.time.Duration
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertTrue

class ScanDirtyPathsDeadlineTest {
    private val root: Path = Files.createTempDirectory("kscope-scan-status")

    @AfterTest
    fun cleanUp() {
        TemporaryTree.deleteEventually(root)
    }

    @Test
    fun `a Git status that never ends records no dirty paths and returns at the limit`() {
        val checkouts = listOf(Checkout(root, "a".repeat(HEAD_LENGTH), tree = true, id = "stalled"))

        val recorded = assertTimeoutPreemptively(
            Duration.ofSeconds(WAIT_SECONDS),
            ThrowingSupplier { ScanDirtyPaths(hangingGit(), limitMillis = LIMIT_MILLIS).of(checkouts) },
        )

        assertTrue(recorded.isEmpty(), recorded.toString())
    }

    private fun hangingGit(): String {
        val windows = System.getProperty("os.name").startsWith("Windows")
        val script = root.resolve(if (windows) "hanging-git.cmd" else "hanging-git")
        val body = if (windows) "@ping -n 3 127.0.0.1 > nul\r\n" else "#!/bin/sh\nexec sleep 3\n"
        Files.writeString(script, body)
        script.toFile().setExecutable(true)
        return script.toString()
    }

    private companion object {
        const val HEAD_LENGTH = 40
        const val LIMIT_MILLIS = 300L
        const val WAIT_SECONDS = 20L
    }
}
