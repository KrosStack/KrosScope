package io.github.krosstack.kscope.analyzer.kotlin.worker.aa

import io.github.krosstack.kscope.analyzer.kotlin.worker.ResponseWriter
import io.github.krosstack.kscope.analyzer.kotlin.worker.SampleWorkspace
import io.github.krosstack.kscope.analyzer.kotlin.worker.WorkerService
import io.github.krosstack.kscope.model.Platform
import io.github.krosstack.kscope.model.SourceSetId
import io.github.krosstack.kscope.spi.SyntheticSource
import io.github.krosstack.kscope.spi.worker.WorkerRequest
import org.junit.jupiter.api.io.TempDir
import java.io.IOException
import java.io.Writer
import java.nio.file.FileSystemException
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs

class SyntheticCleanupTest {
    private fun stub(path: String) = SyntheticSource(path, "kotlin", "package gen\n", SourceSetId("replaced"), "test")

    private fun moduleWith(vararg stubs: SyntheticSource) = SampleWorkspace.module(
        "gen",
        Platform.JVM,
        SampleWorkspace.sourceSet("gen", "main", "generated/main", syntheticSources = stubs.toList()),
    )

    private fun rootContaining(virtualPath: String): Path =
        Files.list(Path.of(System.getProperty("java.io.tmpdir"))).use { paths ->
            paths.filter { Files.isRegularFile(it.resolve("0").resolve(virtualPath)) }.toList().single()
        }

    private fun syntheticRootOf(path: Path): Path = generateSequence(path) { it.parent }.first {
        it.fileName?.toString()?.startsWith("kscope-synthetic") == true
    }

    @Test
    fun `a failure while writing the stubs removes what was written`() {
        val failure = assertFailsWith<IOException> {
            SyntheticRoots.write(listOf(moduleWith(stub("gen/Foo.kt"), stub("gen/Foo.kt/Bar.kt"))))
        }
        val path = Path.of(assertIs<FileSystemException>(failure).file)

        assertEquals(false, Files.exists(syntheticRootOf(path)))
    }

    @Test
    fun `a client that stops reading cleans its own sources while another operation closes`(@TempDir root: Path) {
        val unrelated = SyntheticRoots.write(listOf(moduleWith(stub("other/R.kt"))))
        try {
            stoppedClient(unrelated, "${root.fileName}/R.kt")
        } finally {
            unrelated.close()
        }
    }

    private fun stoppedClient(unrelated: SyntheticRoots, virtualPath: String) {
        var ownedRoot: Path? = null
        val closedPipe = object : Writer() {
            override fun write(chars: CharArray, offset: Int, length: Int) {
                ownedRoot = rootContaining(virtualPath)
                unrelated.close()
                throw IOException("closed")
            }

            override fun flush() = Unit

            override fun close() = Unit
        }
        val request = WorkerRequest.Analyze("a-1", listOf(moduleWith(stub(virtualPath))))

        assertFailsWith<IOException> { WorkerService(ResponseWriter(closedPipe)).analyze(request) }

        assertEquals(false, Files.exists(checkNotNull(ownedRoot)))
    }
}
