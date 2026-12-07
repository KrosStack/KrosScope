package io.github.krosstack.kscope.analyzer.jni.loads

import io.github.krosstack.kscope.analyzer.jni.NativeWorkspace
import io.github.krosstack.kscope.model.ArtifactRef
import io.github.krosstack.kscope.model.DiagnosticSeverity
import io.github.krosstack.kscope.model.Fact
import io.github.krosstack.kscope.spi.WorkspaceFiles
import java.nio.file.NoSuchFileException
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals

class LoadRetryProbeTest {
    @Test
    fun `a partial read failure leaves only errors so the source set is retried`() {
        val contents = mapOf(
            "bridge/A.kt" to "System.loadLibrary(\"first\")",
            "bridge/B.kt" to "System.loadLibrary(\"second\")",
        )
        val workspace = NativeWorkspace(contents)
        val files = object : WorkspaceFiles {
            override fun read(ref: ArtifactRef): ByteArray = if (ref.path.value == "bridge/B.kt") {
                throw NoSuchFileException(ref.path.value)
            } else {
                contents.getValue(ref.path.value).toByteArray()
            }

            override fun absolutePath(ref: ArtifactRef): Path = Path.of(ref.path.value)
        }
        val failed = workspace.produce(LoadCallProducer(), readFrom = files).single().facts
        assertEquals(emptyList(), failed.filterIsInstance<Fact.OfSymbol>())
        assertEquals(
            listOf(DiagnosticSeverity.ERROR),
            failed.filterIsInstance<Fact.OfDiagnostic>().map { it.value.severity },
        )
        val recovered = workspace.symbols(LoadCallProducer()).map { it.name }
        assertEquals(listOf("first", "second"), recovered)
    }
}
