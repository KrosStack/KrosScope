package io.github.krosstack.kscope.diagram.emit.structure

import io.github.krosstack.kscope.diagram.Diagram
import io.github.krosstack.kscope.diagram.DiagramBuilder
import io.github.krosstack.kscope.diagram.DiagramEdge
import io.github.krosstack.kscope.diagram.DiagramFacts
import io.github.krosstack.kscope.diagram.DiagramGraph
import io.github.krosstack.kscope.diagram.DiagramKind
import io.github.krosstack.kscope.diagram.DiagramRequest
import io.github.krosstack.kscope.diagram.DiagramResult
import io.github.krosstack.kscope.diagram.DrawnState
import io.github.krosstack.kscope.diagram.ReasonNode
import io.github.krosstack.kscope.diagram.groupedFacts
import io.github.krosstack.kscope.diagram.moduleFacts
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

internal class StructureMarksTest {
    @Test
    fun `an unresolved test dependency has only the reason key with or without tests`() {
        val facts = moduleFacts(":a", ":b")
        facts.links += facts.link(0, 1, DrawnState.UNRESOLVED)
            .copy(attributes = mapOf("configuration" to "testImplementation"))
        val expected = "Dotted box: dependencies that could not be resolved, with the reason and how many."
        val requests = listOf(
            DiagramRequest(DiagramKind.MODULES, withUnresolved = true),
            DiagramRequest(DiagramKind.MODULES, withUnresolved = true, withTests = true),
        )
        for (request in requests) {
            val diagram = build(facts, request)
            assertEquals(1, diagram.edges.size)
            assertTrue(diagram.edges.single().isTest)
            assertEquals(listOf(expected), diagram.legend)
            assertTrue("%% $expected\n" in StructureMermaid.render(diagram))
            assertTrue("// $expected\n" in StructureDot.render(diagram))
            assertFalse("Dashed arrow: only tests need it." in StructureMermaid.render(diagram))
            assertFalse("Dashed arrow: only tests need it." in StructureDot.render(diagram))
        }
    }

    @Test
    fun `a resolved test pair adds the test key beside the reason key`() {
        val facts = moduleFacts(":a", ":b")
        facts.links += listOf(
            facts.link(0, 1, DrawnState.UNRESOLVED),
            facts.link(0, 1),
        ).map { it.copy(attributes = mapOf("configuration" to "testImplementation")) }
        val diagram = build(facts, DiagramRequest(DiagramKind.MODULES, withTests = true, withUnresolved = true))
        val expected = "Dashed arrow: only tests need it."
        assertEquals(2, diagram.edges.size)
        assertTrue(expected in diagram.legend)
        assertTrue("%% $expected\n" in StructureMermaid.render(diagram))
        assertTrue("// $expected\n" in StructureDot.render(diagram))
    }

    @Test
    fun `reason membership overrides cycle test and likely marks in both formats`() {
        val facts = moduleFacts(":a", ":b")
        facts.links += facts.link(0, 1)
        val base = build(facts)
        val expected = "Dotted box: dependencies that could not be resolved, with the reason and how many."
        for (kind in listOf(DiagramKind.MODULES, DiagramKind.COMPONENTS)) {
            for (isTest in listOf(false, true)) {
                val edge = base.edges.single().copy(
                    to = "missing",
                    weakest = DrawnState.PROBABLE,
                    isCycle = true,
                    isTest = isTest,
                )
                val diagram = base.copy(
                    kind = kind,
                    reasons = listOf(ReasonNode("missing", "missing", 1)),
                    edges = listOf(edge),
                )
                assertEquals(listOf(expected), StructureComments.key(diagram))
                assertTrue(StructureComments.counts(diagram).isEmpty())
                assertTrue("n1 -.-> missing\n" in StructureMermaid.render(diagram))
                assertTrue("n1 -> missing [style=dotted];" in StructureDot.render(diagram))
            }
        }
    }

    @Test
    fun `the module key follows drawn marks in the specified order`() {
        val request = DiagramRequest(
            DiagramKind.MODULES,
            node = ":module0",
            depth = 2,
            withTests = true,
            withShortcuts = true,
            withUnresolved = true,
        )
        val diagram = build(DiagramFacts(), request)
        assertEquals(
            listOf(
                "Heavy arrow: part of a dependency cycle.",
                "Dashed arrow: only tests need it.",
                "Heavy border: the module you named.",
                "Dotted box: dependencies that could not be resolved, with the reason and how many.",
            ),
            diagram.legend,
        )
        val cut = build(DiagramFacts(), request.copy(links = 0))
        assertEquals(listOf("Heavy border: the module you named."), cut.legend)
        val mermaid = StructureMermaid.render(cut)
        assertTrue("classDef selected stroke-width:3px" in mermaid)
        assertFalse("classDef reason" in mermaid)
        assertFalse("Heavy arrow" in mermaid)
    }

    @Test
    fun `the group key is present only when a counted box remains`() {
        val diagram = build(groupedFacts())
        assertEquals(
            listOf("A box with a count is a group of modules; \"kscope diagram modules NAME\" opens it."),
            diagram.legend,
        )
        val key = diagram.legend.single()
        assertTrue("%% $key\n" in StructureMermaid.render(diagram))
        assertTrue("// $key\n" in StructureDot.render(diagram))
        assertTrue("g1[\"core<br/>14 modules\"]" in StructureMermaid.render(diagram))
        assertTrue("g1 [label=\"core\\n14 modules\"]" in StructureDot.render(diagram))
        assertTrue(build(groupedFacts(), DiagramRequest(DiagramKind.MODULES, links = 0)).legend.isEmpty())
    }

    @Test
    fun `module uncertain production lines stay solid while cycle and test marks remain distinct`() {
        val facts = moduleFacts(":a", ":b", ":c", ":d")
        facts.links += listOf(
            facts.link(0, 1),
            facts.link(1, 0),
            facts.link(1, 2, DrawnState.HEURISTIC),
            facts.link(2, 3).copy(attributes = mapOf("configuration" to "testImplementation")),
        )
        val diagram = build(facts, DiagramRequest(DiagramKind.MODULES, withTests = true))
        val mermaid = StructureMermaid.render(diagram)
        assertTrue("n1 ==> n2" in mermaid)
        assertTrue("n2 --> n3" in mermaid)
        assertTrue("n3 -.-> n4" in mermaid)
        val dot = StructureDot.render(diagram)
        assertTrue("n1 -> n2 [style=bold]" in dot)
        assertTrue("n2 -> n3 [style=solid]" in dot)
        assertTrue("n3 -> n4 [style=dashed]" in dot)
    }

    @Test
    fun `labels are escaped while comments preserve punctuation and replace line breaks`() {
        val name = ":" + "long".repeat(30) + "\"&|<tail>"
        val facts = moduleFacts(name)
        val diagram = build(facts)
        val mermaid = StructureMermaid.render(diagram)
        assertTrue("long".repeat(30) + "#34;#38;#124;#60;tail#62;" in mermaid)
        assertTrue("long".repeat(30) + "\\\"&|<tail>" in StructureDot.render(diagram))
        assertFalse("legend[" in mermaid)
        assertFalse("footer[" in mermaid)
        assertFalse("layout:" in mermaid)
        val unsafe = diagram.copy(title = "quote\"|<tag>", legend = listOf("quote\"|<tag>\r\nnext\rlast\nend"))
        assertTrue("%% quote\"|<tag> next last end\n" in StructureMermaid.render(unsafe))
        assertTrue("title: \"quote\\\"|<tag>\"" in StructureMermaid.render(unsafe))
        assertTrue("// quote\"|<tag> next last end\n" in StructureDot.render(unsafe))
    }

    @Test
    fun `likely counts only resolved probable and heuristic lines between boxes`() {
        val facts = moduleFacts(":a", ":b", ":c", ":d", ":e")
        facts.links += listOf(
            facts.link(0, 1, DrawnState.PROBABLE),
            facts.link(1, 2, DrawnState.HEURISTIC),
            facts.link(2, 3, DrawnState.UNRESOLVED),
            facts.link(3, 4, DrawnState.NOT_ANALYSED),
        )
        val diagram = build(facts, DiagramRequest(DiagramKind.MODULES, withUnresolved = true))
        val expected = "2 dependencies are likely, not certain; --format json says which."
        assertEquals(listOf(expected), StructureComments.counts(diagram))
        val reasonIds = diagram.reasons.map { it.id }.toSet()
        val unresolved = diagram.copy(edges = diagram.edges.filter { it.to in reasonIds })
        assertTrue(StructureComments.counts(unresolved).isEmpty())
    }

    @Test
    fun `a reason box formats thousands without cutting the reason`() {
        val reason = "missing-" + "dependency-".repeat(10)
        val edge = DiagramEdge(
            "n1",
            "r1",
            "depends_on",
            DrawnState.UNRESOLVED,
            mapOf(DrawnState.UNRESOLVED to 1_052),
            mapOf("BUILD_MODEL" to 1_052),
        )
        val diagram = build(moduleFacts(":a")).copy(
            reasons = listOf(ReasonNode("r1", reason, 1_052)),
            edges = listOf(edge),
        )
        assertTrue("could not be resolved: $reason (1,052)" in StructureMermaid.render(diagram))
        assertTrue("could not be resolved: $reason (1,052)" in StructureDot.render(diagram))
    }

    private fun build(facts: DiagramFacts, request: DiagramRequest = DiagramRequest(DiagramKind.MODULES)): Diagram =
        (DiagramBuilder(DiagramGraph(fixture = facts)).build(request) as DiagramResult.Built).diagram
}
