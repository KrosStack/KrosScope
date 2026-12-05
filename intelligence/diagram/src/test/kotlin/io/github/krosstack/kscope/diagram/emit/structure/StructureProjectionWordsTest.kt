package io.github.krosstack.kscope.diagram.emit.structure

import io.github.krosstack.kscope.diagram.Diagram
import io.github.krosstack.kscope.diagram.DiagramKind
import io.github.krosstack.kscope.diagram.DrawnState
import io.github.krosstack.kscope.diagram.Omission
import io.github.krosstack.kscope.diagram.emit.DiagramJson
import org.junit.jupiter.api.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

internal class StructureProjectionWordsTest {
    private fun diagram(omitted: Omission): Diagram = Diagram(
        DiagramKind.MODULES,
        "Test",
        emptyList(),
        emptyList(),
        emptyList(),
        emptyList(),
        omitted.copy(linksByState = DrawnState.entries.associateWith { 0 }),
        emptyList(),
    )

    @Test
    fun `structure projection reasons are comments with the right node noun`() {
        for ((kind, noun) in listOf(DiagramKind.MODULES to "module", DiagramKind.COMPONENTS to "repository")) {
            val picture = diagram(Omission(0, emptyMap(), withoutNode = 2, withinNode = 3)).copy(kind = kind)
            val words = "2 links have an end that is no $noun: " +
                "a library, a spec file or a target of another build system."
            assertTrue("%% $words" in StructureMermaid.render(picture))
            assertTrue("// $words" in StructureDot.render(picture))
            assertTrue("%% 3 links are inside one $noun." in StructureMermaid.render(picture))
            assertFalse("footer[" in StructureMermaid.render(picture))
            val json = DiagramJson.render(picture)
            assertTrue(json.contains("\"withoutNode\": 2"))
            assertTrue(json.contains("\"withinNode\": 3"))
        }
    }
}
