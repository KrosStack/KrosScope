package io.github.krosstack.kscope.diagram.build

import io.github.krosstack.kscope.diagram.Diagram
import io.github.krosstack.kscope.diagram.DiagramBuilder
import io.github.krosstack.kscope.diagram.DiagramGraph
import io.github.krosstack.kscope.diagram.DiagramKind
import io.github.krosstack.kscope.diagram.DiagramRequest
import io.github.krosstack.kscope.diagram.DiagramResult
import io.github.krosstack.kscope.diagram.emit.structure.StructureDot
import io.github.krosstack.kscope.diagram.emit.structure.StructureMermaid
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

internal class ComponentLinesTest {
    @Test
    fun `each connection uses the outgoing words and only uncertain connections are dashed`() {
        val diagram = build()
        val mermaid = StructureMermaid.render(diagram)
        assertEquals(6, diagram.edges.size)
        assertTrue("n1 -.->|\"depends on, by Maven coordinates\"| n2" in mermaid)
        assertTrue("n1 -->|\"depends on, through a JAR file\"| n2" in mermaid)
        assertTrue("n2 -.->|\"is served by\"| n1" in mermaid)
        assertTrue("n2 -.->|\"loads native code from\"| n1" in mermaid)
        assertTrue("Dashed arrow: likely, not certain." in diagram.legend)
        assertTrue("style=dashed, label=\"is served by\"" in StructureDot.render(diagram))
        assertEquals("loads native code from", diagram.edges.single { it.label == "binds:native-library" }.words)
        assertTrue(diagram.edges.all { it.words != null && ";" !in it.label })
    }

    @Test
    fun `a named repository is selected and scopes to zero or one step`() {
        val request = DiagramRequest(DiagramKind.COMPONENTS, node = "alpha", depth = 0)
        val alone = build(request)
        assertEquals(listOf("alpha"), alone.nodes.map { it.label })
        assertTrue(alone.nodes.single().selected)
        assertEquals("Repositories within 0 steps of alpha: 1 repository, 0 connections", alone.title)
        val reached = build(request.copy(depth = 1))
        assertEquals(2, reached.nodes.size)
        assertEquals("Repositories within 1 step of alpha: 2 repositories, 6 connections", reached.title)
        assertTrue("Heavy border: the repository you named." in reached.legend)
    }

    @Test
    fun `unresolved links are counted by default and drawn as dotted reason lines when requested`() {
        val default = build()
        assertEquals(5, default.omitted.unresolved)
        assertTrue(default.reasons.isEmpty())
        val included = build(DiagramRequest(DiagramKind.COMPONENTS, withUnresolved = true))
        assertEquals(0, included.omitted.unresolved)
        assertEquals(listOf(3, 2), included.reasons.map { it.count })
        assertEquals(11, included.edges.size)
        assertTrue("style=dotted" in StructureDot.render(included))
        assertTrue("classDef reason stroke-dasharray:2 3" in StructureMermaid.render(included))
    }

    @Test
    fun `tests and shortcuts options change nothing for components`() {
        assertEquals(build(), build(DiagramRequest(DiagramKind.COMPONENTS, withTests = true, withShortcuts = true)))
    }

    @Test
    fun `a budget uses connection and repository nouns and a selected repository survives`() {
        val diagram = build(DiagramRequest(DiagramKind.COMPONENTS, node = "alpha", links = 0))
        val mermaid = StructureMermaid.render(diagram)
        assertEquals(listOf("alpha"), diagram.nodes.map { it.label })
        assertTrue("6 connections are left out by the limit of 0 lines (--links)." in mermaid)
        assertTrue("1 repository without a drawn connection is left out with them." in mermaid)
        assertFalse("likely, not certain" in mermaid)
    }

    @Test
    fun `unknown repositories return not found`() {
        assertEquals(
            DiagramResult.NotFound("missing"),
            DiagramBuilder(DiagramGraph()).build(
                DiagramRequest(DiagramKind.COMPONENTS, node = "missing"),
            ),
        )
    }

    private fun build(request: DiagramRequest = DiagramRequest(DiagramKind.COMPONENTS)): Diagram =
        (DiagramBuilder(DiagramGraph()).build(request) as DiagramResult.Built).diagram
}
