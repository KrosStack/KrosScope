package io.github.krosstack.kscope.diagram

import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

internal class StructureRulesTest {
    @Test
    fun `shortcuts and test only pairs are left out and cycles remain`() {
        val diagram = build()
        assertEquals(1, diagram.omitted.shortcuts)
        assertEquals(1, diagram.omitted.testOnly)
        assertEquals(2, diagram.edges.count { it.isCycle })
        assertTrue(diagram.edges.none { it.isShortcut || it.isTest })
        assertTrue(diagram.edges.all { ";" !in it.label && "[cycle]" !in it.label })
    }

    @Test
    fun `all options draw the flagged lines and unresolved reasons`() {
        val diagram = build(
            DiagramRequest(
                DiagramKind.MODULES,
                withTests = true,
                withShortcuts = true,
                withUnresolved = true,
            ),
        )
        assertEquals(1, diagram.edges.count { it.isShortcut })
        assertEquals(1, diagram.edges.count { it.isTest })
        assertEquals(2, diagram.reasons.size)
        assertTrue(diagram.nodes.any { node -> diagram.edges.none { it.from == node.id || it.to == node.id } })
    }

    @Test
    fun `a pair declared for production and tests is production`() {
        val facts = DiagramFacts()
        facts.links += facts.link(0, 1).copy(attributes = mapOf("configuration" to "testImplementation"))
        val diagram = (
            DiagramBuilder(DiagramGraph(fixture = facts)).build(
                DiagramRequest(DiagramKind.MODULES),
            ) as DiagramResult.Built
            ).diagram
        val edge = diagram.edges.single { it.from == "n1" && it.to == "n2" }
        assertFalse(edge.isTest)
        assertEquals(3, edge.byState.values.sum())
    }

    @Test
    fun `unknown modules and groups return not found`() {
        assertEquals(
            DiagramResult.NotFound("absent"),
            DiagramBuilder(DiagramGraph()).build(
                DiagramRequest(DiagramKind.MODULES, node = "absent"),
            ),
        )
    }

    private fun build(request: DiagramRequest = DiagramRequest(DiagramKind.MODULES)): Diagram =
        (DiagramBuilder(DiagramGraph(fixture = allModuleFacts())).build(request) as DiagramResult.Built).diagram
}
