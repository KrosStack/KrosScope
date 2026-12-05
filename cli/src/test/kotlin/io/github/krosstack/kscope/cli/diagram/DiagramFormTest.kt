package io.github.krosstack.kscope.cli.diagram

import io.github.krosstack.kscope.diagram.flow.Flow
import io.github.krosstack.kscope.diagram.flow.FlowBand
import io.github.krosstack.kscope.diagram.flow.FlowBox
import io.github.krosstack.kscope.diagram.flow.FlowCounts
import io.github.krosstack.kscope.diagram.flow.FlowKind
import io.github.krosstack.kscope.diagram.flow.role.Role
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

internal class DiagramFormTest {
    @Test
    fun `the picture form selects Mermaid rendering while JSON retains the same model`() {
        val flow = Flow(
            FlowKind.DECLARATION,
            "b0",
            listOf(FlowBand("app", ":app")),
            listOf(FlowBox("b0", name = "run", role = Role.FUNCTION, proof = "kind", band = 0, row = 0, depth = 0)),
            emptyList(),
            emptyList(),
            FlowCounts(1),
        )
        val chart = DiagramFormat.MERMAID.render(flow, DiagramForm.FLOWCHART, null, null)
        val sequence = DiagramFormat.MERMAID.render(flow, DiagramForm.SEQUENCE, null, null)
        assertTrue("flowchart TB" in chart)
        assertTrue("title: \"Flow of run\"" in chart)
        assertTrue("sequenceDiagram" in sequence)
        assertTrue("title: \"Sequence of run\"" in sequence)
        assertEquals(
            DiagramFormat.JSON.render(flow, DiagramForm.FLOWCHART, null, null),
            DiagramFormat.JSON.render(flow, DiagramForm.SEQUENCE, null, null),
        )
    }
}
