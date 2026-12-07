package io.github.krosstack.kscope.analyzer.android.aidl.stub

import io.github.krosstack.kscope.analyzer.android.aidl.AidlWorkspace
import io.github.krosstack.kscope.analyzer.android.aidl.syncSample
import io.github.krosstack.kscope.model.ArtifactRef
import io.github.krosstack.kscope.model.DiagnosticSeverity
import io.github.krosstack.kscope.model.Fact
import io.github.krosstack.kscope.spi.WorkspaceFiles
import java.io.IOException
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals

class AidlSurfaceReadFailureTest {
    private val unreadable = object : WorkspaceFiles {
        override fun read(ref: ArtifactRef): ByteArray = throw IOException("the disk is gone")

        override fun absolutePath(ref: ArtifactRef): Path = Path.of(ref.path.value)
    }

    @Test
    fun `a file that cannot be read gives an error and no stub, so that the unit is retried`() {
        val synthesis = AidlWorkspace(syncSample()).synthesize(readFrom = unreadable)
        assertEquals(emptyList(), synthesis.sources)
        val severities = synthesis.batches.map { batch ->
            batch.facts.filterIsInstance<Fact.OfDiagnostic>().map { it.value.severity }
        }
        assertEquals(List(synthesis.batches.size) { listOf(DiagnosticSeverity.ERROR) }, severities)
    }
}
