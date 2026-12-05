package io.github.krosstack.kscope.semantic.worker

import io.github.krosstack.kscope.semantic.worker.runtime.WindowsRuntimeCheck
import io.github.krosstack.kscope.spi.embedding.EmbeddingProtocol
import io.github.krosstack.kscope.spi.embedding.EmbeddingResponse
import org.junit.jupiter.api.io.TempDir
import java.io.StringWriter
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertIs

class WorkerStartupTest {
    @Test
    fun `missing payload precedes runtime and provider checks`(@TempDir directory: Path) {
        val protocol = StringWriter()
        val exit = startWorker(
            WorkerArguments(arrayOf(directory.toString(), "cuda")),
            protocol.buffered(),
            runtimeCheck = { error("Runtime check must follow payload validation") },
            cudaAvailable = { error("Provider check must follow payload validation") },
            nativeDirectory = directory,
        )
        val failure = assertIs<EmbeddingResponse.Failed>(EmbeddingProtocol.decodeResponse(protocol.toString().trim()))
        assertContains(failure.reason, "onnxruntime' not found")
        assertEquals(0, exit)
    }

    @Test
    fun `runtime refusal precedes provider initialization`(@TempDir directory: Path) {
        val protocol = StringWriter()
        val exit = startWorker(
            WorkerArguments(arrayOf(directory.toString(), "cuda")),
            protocol.buffered(),
            runtimeCheck = { WindowsRuntimeCheck.Verdict(false, "Incompatible test runtime") },
            cudaAvailable = { error("A refused runtime must never touch ONNX") },
            nativeDirectory = null,
        )
        val failure = assertIs<EmbeddingResponse.Failed>(EmbeddingProtocol.decodeResponse(protocol.toString().trim()))
        assertEquals("Incompatible test runtime", failure.reason)
        assertEquals(78, exit)
    }
}
