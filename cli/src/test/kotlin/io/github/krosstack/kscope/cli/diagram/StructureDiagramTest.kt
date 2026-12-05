package io.github.krosstack.kscope.cli.diagram

import io.github.krosstack.kscope.diagram.DiagramKind
import io.github.krosstack.kscope.diagram.DiagramRequest
import kotlin.test.Test
import kotlin.test.assertEquals

class StructureDiagramTest {
    @Test
    fun `format and options decide all structural request fields in one place`() {
        val cases = listOf(DiagramKind.MODULES, DiagramKind.COMPONENTS).flatMap { kind ->
            DiagramFormat.entries.flatMap { format -> (0..7).map { flags -> Triple(kind, format, flags) } }
        }
        for ((kind, format, flags) in cases) {
            val options = DiagramRequest(
                kind,
                node = "core",
                depth = 2,
                links = 5,
                characters = 2_000,
                withTests = flags and 1 != 0,
                withShortcuts = flags and 2 != 0,
                withUnresolved = flags and 4 != 0,
            )
            val expected = if (format == DiagramFormat.JSON) {
                options.copy(withTests = true, withShortcuts = true, withUnresolved = true)
            } else {
                options
            }
            assertEquals(expected, StructureDiagram.request(options, format), "$kind $format $flags")
        }
    }
}
