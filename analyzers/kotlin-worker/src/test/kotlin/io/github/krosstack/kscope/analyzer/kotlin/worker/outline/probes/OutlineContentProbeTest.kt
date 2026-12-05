package io.github.krosstack.kscope.analyzer.kotlin.worker.outline.probes

import io.github.krosstack.kscope.analyzer.kotlin.worker.ResponseWriter
import io.github.krosstack.kscope.analyzer.kotlin.worker.Sha256
import io.github.krosstack.kscope.analyzer.kotlin.worker.WorkerService
import io.github.krosstack.kscope.model.ArtifactRef
import io.github.krosstack.kscope.model.ContentHash
import io.github.krosstack.kscope.model.ReasonCode
import io.github.krosstack.kscope.model.RepoPath
import io.github.krosstack.kscope.model.RepositoryId
import io.github.krosstack.kscope.spi.worker.WorkerFile
import io.github.krosstack.kscope.spi.worker.WorkerProtocol
import io.github.krosstack.kscope.spi.worker.WorkerRequest
import io.github.krosstack.kscope.spi.worker.WorkerResponse
import org.junit.jupiter.api.io.TempDir
import java.io.StringWriter
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals

class OutlineContentProbeTest {
    @Test
    fun `a script changed since inventory is rejected instead of outlined`(@TempDir root: Path) {
        val text = "dependencies { implementation(\"g:a:1\") }"
        val path = Files.writeString(root.resolve("build.gradle.kts"), text)
        val source = WorkerFile(
            ArtifactRef(RepositoryId("sample"), RepoPath("build.gradle.kts")),
            path.toString(),
            ContentHash(Sha256.hex(text.toByteArray(Charsets.UTF_8))),
        )
        Files.writeString(path, "dependencies { api(\"g:a:1\") }")
        val output = StringWriter()

        WorkerService(ResponseWriter(output)).outlineScripts(WorkerRequest.OutlineScripts("outline", listOf(source)))

        val responses = output.toString().lineSequence().filter { it.isNotBlank() }
            .map(WorkerProtocol::decodeResponse).toList()
        assertEquals(
            listOf(
                WorkerResponse.Failed(
                    "outline",
                    ReasonCode("kotlin.script-unreadable"),
                    "The script build.gradle.kts cannot be read",
                ),
            ),
            responses,
        )
    }
}
