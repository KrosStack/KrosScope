package io.github.krosstack.kscope.analyzer.kotlin.worker.digest

import io.github.krosstack.kscope.spi.worker.WorkerResponse
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals

class UnreadableDigestProbeTest {
    @Test
    fun `a missing Java source stays unconfirmed`(@TempDir root: Path) {
        val fixture = DigestFixture(root)
        val source = fixture.file("Java.java")

        assertEquals(listOf(WorkerResponse.Completed("d-1")), fixture.responses(listOf(source)))
    }

    @Test
    fun `a changed script stays unconfirmed`(@TempDir root: Path) {
        val fixture = DigestFixture(root)
        val source = fixture.file("Build.kts", "println(1)")
        Files.writeString(root.resolve("Build.kts"), "println(2)")

        assertEquals(listOf(WorkerResponse.Completed("d-1")), fixture.responses(listOf(source)))
    }
}
