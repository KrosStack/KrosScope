package io.github.krosstack.kscope.analyzer.compose

import io.github.krosstack.kscope.analyzer.compose.res.ComposeResSynthesizer
import io.github.krosstack.kscope.model.ArtifactRef
import io.github.krosstack.kscope.model.DiagnosticSeverity
import io.github.krosstack.kscope.model.Fact
import io.github.krosstack.kscope.model.OwnershipKind
import io.github.krosstack.kscope.spi.WorkspaceFiles
import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ResSynthesisReadFailureTest {
    @Test
    fun `an unreadable definition marks its owner incomplete and same bytes restore every accessor`() {
        val fixture = ResourceReadFixture()
        var unreadable = true
        val files = object : WorkspaceFiles by fixture.tree.files {
            override fun read(ref: ArtifactRef): ByteArray {
                if (unreadable) throw IOException("unavailable")
                return fixture.tree.files.read(ref)
            }
        }
        val request = fixture.request(files, OwnershipKind.MODULE)
        val facts = mutableListOf<Fact>()
        val synthesizer = ComposeResSynthesizer()
        val failed = synthesizer.synthesize(request) { facts += it.facts }
        val errors = facts.filterIsInstance<Fact.OfDiagnostic>()
            .filter { it.value.severity == DiagnosticSeverity.ERROR }
        assertEquals(setOf(request.units.single().owner), failed.incompleteOwners)
        assertTrue(errors.single().value.message.contains(fixture.path))
        unreadable = false
        val recovered = synthesizer.synthesize(request) {}
        val expected = synthesizer.synthesize(request.copy(files = fixture.tree.files)) {}
        assertTrue(recovered.incompleteOwners.isEmpty())
        assertEquals(expected, recovered)
    }
}
