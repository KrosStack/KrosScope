package io.github.krosstack.kscope.analyzer.jni.libraries

import io.github.krosstack.kscope.analyzer.jni.NativeWorkspace
import io.github.krosstack.kscope.model.DiagnosticSeverity
import io.github.krosstack.kscope.model.Fact
import io.github.krosstack.kscope.model.TextRange
import kotlin.test.Test
import kotlin.test.assertEquals

class CargoManifestTest {
    @Test
    fun `a name that repeats the key is located at the value`() {
        val library = CargoLibraryReader().read("[lib]\nname = \"name\"\ncrate-type = [\"cdylib\"]\n").single()
        assertEquals(TextRange(2, 9, 2, 13), library.nameRange)
    }

    @Test
    fun `a manifest that does not parse is reported and not taken for one without a library`() {
        val workspace = NativeWorkspace(mapOf("bridge/Cargo.toml" to "[lib\nname = \"a\"\ncrate-type = [\"cdylib\"]\n"))
        val diagnostics = workspace.produce(LibraryTargetProducer()).flatMap { it.facts }
            .filterIsInstance<Fact.OfDiagnostic>().map { it.value }
        assertEquals(listOf(DiagnosticSeverity.WARNING), diagnostics.map { it.severity })
        assertEquals(listOf("jni.unparsable"), diagnostics.map { it.code.value })
    }
}
