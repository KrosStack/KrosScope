package io.github.krosstack.kscope.diagram.emit.structure

import io.github.krosstack.kscope.diagram.Diagram
import io.github.krosstack.kscope.diagram.DiagramBuilder
import io.github.krosstack.kscope.diagram.DiagramGraph
import io.github.krosstack.kscope.diagram.DiagramKind
import io.github.krosstack.kscope.diagram.DiagramRequest
import io.github.krosstack.kscope.diagram.DiagramResult
import io.github.krosstack.kscope.diagram.DrawnState
import io.github.krosstack.kscope.diagram.emit.DiagramJson
import io.github.krosstack.kscope.diagram.moduleFacts
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

internal class StructurePlacementTest {
    @Test
    fun `mixed pictures anchor the first deepest box to the first isolated box in both directions`() {
        for (kind in listOf(DiagramKind.MODULES, DiagramKind.COMPONENTS)) {
            val diagram = picture().copy(kind = kind)
            val mermaid = StructureMermaid.render(diagram)
            val dot = StructureDot.render(diagram)
            val direction = if (kind == DiagramKind.MODULES) "TB" else "LR"
            assertTrue("flowchart $direction" in mermaid)
            assertEquals(listOf("  n3 ~~~ n5"), mermaid.lines().filter { "~~~" in it })
            assertEquals(listOf("  n3 -> n5 [style=invis];"), dot.lines().filter { "style=invis" in it })
            assertTrue(mermaid.indexOf("n4 -.-> r1") < mermaid.indexOf("n3 ~~~ n5"))
            assertTrue(mermaid.indexOf("n3 ~~~ n5") < mermaid.indexOf("classDef reason"))
            assertTrue(dot.indexOf("n4 -> r1") < dot.indexOf("n3 -> n5 [style=invis]"))
            assertTrue(dot.indexOf("n3 -> n5 [style=invis]") < dot.indexOf("\n}"))
        }
    }

    @Test
    fun `connected pictures have no invisible link`() {
        val diagram = picture().let { it.copy(nodes = it.nodes.take(4)) }
        assertFalse("not connected" in StructureMermaid.render(diagram))
        assertFalse("~~~" in StructureMermaid.render(diagram))
        assertFalse("style=invis" in StructureDot.render(diagram))
    }

    @Test
    fun `pictures without any lines have no invisible link`() {
        val diagram = picture().copy(edges = emptyList(), reasons = emptyList())
        assertFalse("not connected" in StructureMermaid.render(diagram))
        assertFalse("~~~" in StructureMermaid.render(diagram))
        assertFalse("style=invis" in StructureDot.render(diagram))
    }

    @Test
    fun `placement leaves titles counts and keys unchanged`() {
        val diagram = picture()
        val connected = diagram.copy(nodes = diagram.nodes.take(4))
        val mermaid = StructureMermaid.render(diagram)
        val dot = StructureDot.render(diagram)
        assertTrue("n3 ~~~ n5" in mermaid)
        assertTrue("n3 -> n5 [style=invis]" in dot)
        assertEquals(
            StructureMermaid.render(connected).lines().filter { it.startsWith("title:") || it.startsWith("%%") },
            mermaid.lines().filter { it.startsWith("title:") || it.startsWith("%%") },
        )
        assertEquals(
            StructureDot.render(connected).lines().filter { it.startsWith("  graph") || it.startsWith("//") },
            dot.lines().filter { it.startsWith("  graph") || it.startsWith("//") },
        )
    }

    @Test
    fun `rendering placement leaves picture json byte identical`() {
        val diagram = picture()
        val before = DiagramJson.render(diagram)
        assertTrue("n3 ~~~ n5" in StructureMermaid.render(diagram))
        assertTrue("n3 -> n5 [style=invis]" in StructureDot.render(diagram))
        assertEquals(before, DiagramJson.render(diagram))
    }

    @Test
    fun `the link limit counts dependencies without counting placement`() {
        val diagram = picture(DiagramRequest(DiagramKind.MODULES, links = 3))
        assertEquals(3, diagram.edges.size)
        assertTrue("n3 ~~~ n5" in StructureMermaid.render(diagram))
        assertTrue("n3 -> n5 [style=invis]" in StructureDot.render(diagram))
    }

    @Test
    fun `the character budget includes placement text`() {
        val diagram = picture()
        val mermaid = StructureMermaid.render(diagram)
        assertTrue("n3 ~~~ n5" in mermaid)
        val size = mermaid.length
        assertEquals(diagram, picture(DiagramRequest(DiagramKind.MODULES, withUnresolved = true, characters = size)))
        val reduced = picture(DiagramRequest(DiagramKind.MODULES, withUnresolved = true, characters = size - 1))
        assertTrue(StructureMermaid.render(reduced).length < size)
        assertTrue(reduced.edges.size < diagram.edges.size)
    }

    private fun picture(
        request: DiagramRequest = DiagramRequest(DiagramKind.MODULES, withUnresolved = true),
    ): Diagram {
        val facts = moduleFacts(":a", ":b", ":c", ":d", ":z", ":zz")
        facts.links += listOf(facts.link(0, 1), facts.link(1, 2), facts.link(1, 3))
        facts.links += facts.link(3, 0, DrawnState.UNRESOLVED)
        return assertIs<DiagramResult.Built>(DiagramBuilder(DiagramGraph(fixture = facts)).build(request)).diagram
    }
}
