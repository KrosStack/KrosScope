package io.github.krosstack.kscope.analyzer.compose

import io.github.krosstack.kscope.model.ArtifactRef
import io.github.krosstack.kscope.model.Diagnostic
import io.github.krosstack.kscope.model.DiagnosticSeverity
import io.github.krosstack.kscope.model.Fact
import io.github.krosstack.kscope.model.OwnershipKind
import io.github.krosstack.kscope.spi.WorkspaceFiles
import java.nio.file.NoSuchFileException
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals

class ResourceReadDiagnosticProbeTest {
    private val fixture = ResourceReadFixture()

    @Test
    fun `unreadable resource diagnostics are identical across checkout roots`() {
        val first = diagnosticAt(Path.of("first-checkout").toAbsolutePath())
        val second = diagnosticAt(Path.of("second-checkout").toAbsolutePath())

        assertEquals(first, second)
        assertEquals("compose.resource.unreadable", first.code.value)
        assertEquals(DiagnosticSeverity.WARNING, first.severity)
        assertEquals("${fixture.path}: it could not be read.", first.message)
    }

    private fun diagnosticAt(root: Path): Diagnostic {
        val files = object : WorkspaceFiles {
            override fun read(ref: ArtifactRef): ByteArray = throw NoSuchFileException(absolutePath(ref).toString())

            override fun absolutePath(ref: ArtifactRef): Path = root.resolve(ref.path.value)
        }
        val facts = mutableListOf<Fact>()
        ComposeResourceProducer().produce(fixture.request(files, OwnershipKind.ARTIFACT)) { facts += it.facts }
        return facts.filterIsInstance<Fact.OfDiagnostic>().single().value
    }
}
