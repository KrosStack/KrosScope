package io.github.krosstack.kscope.diagram.build

import io.github.krosstack.kscope.diagram.Diagram
import io.github.krosstack.kscope.diagram.DiagramBuilder
import io.github.krosstack.kscope.diagram.DiagramFacts
import io.github.krosstack.kscope.diagram.DiagramGraph
import io.github.krosstack.kscope.diagram.DiagramKind
import io.github.krosstack.kscope.diagram.DiagramRequest
import io.github.krosstack.kscope.diagram.DiagramResult
import io.github.krosstack.kscope.diagram.DrawnState
import io.github.krosstack.kscope.diagram.emit.structure.StructureMermaid
import io.github.krosstack.kscope.diagram.groupedFacts
import io.github.krosstack.kscope.diagram.openedGroupFacts
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

internal class GroupPairsTest {
    @Test
    fun `a group pair is production when any of its module pairs is production`() {
        val facts = groupedFacts().apply { links.clear() }
        facts.links += facts.link(0, 14).copy(attributes = mapOf("configuration" to "testImplementation"))
        facts.links += facts.link(1, 15)
        val diagram = build(facts)
        assertEquals(1, diagram.edges.size)
        assertEquals(2, diagram.edges.single().byState.values.sum())
        assertFalse(diagram.edges.single().isTest)
        assertEquals(0, diagram.omitted.testOnly)
    }

    @Test
    fun `cycles on group boxes always remain and are never shortcuts`() {
        val facts = groupedFacts().apply { links.clear() }
        facts.links += listOf(facts.link(0, 14), facts.link(14, 0), facts.link(0, 28), facts.link(28, 14))
        val diagram = build(facts)
        assertEquals(4, diagram.edges.size)
        assertTrue(diagram.edges.all { it.isCycle && !it.isShortcut })
        assertEquals(0, diagram.omitted.shortcuts)
    }

    @Test
    fun `acyclic module dependencies become a cycle after folding groups`() {
        val facts = groupedFacts().apply { links.clear() }
        facts.links += listOf(facts.link(0, 14), facts.link(15, 1))
        val diagram = build(facts)
        val labels = diagram.nodes.associate { it.id to it.label }
        val pairs = diagram.edges.map {
            labels.getValue(it.from) to labels.getValue(it.to)
        }.toSet()
        assertEquals(setOf("core" to "feature", "feature" to "core"), pairs)
        assertTrue(diagram.edges.all { it.isCycle && !it.isShortcut })
        assertEquals(0, diagram.omitted.shortcuts)
        assertTrue("Heavy arrow: part of a dependency cycle." in diagram.legend)
        assertEquals(2, StructureMermaid.render(diagram).lineSequence().count { " ==> " in it })
    }

    @Test
    fun `a module cycle inside one group marks no group line`() {
        val facts = groupedFacts().apply { links.clear() }
        facts.links += listOf(facts.link(0, 1), facts.link(1, 0), facts.link(0, 14))
        val diagram = build(facts)
        assertEquals(2, diagram.omitted.insideGroups)
        assertEquals(1, diagram.edges.size)
        assertFalse(diagram.edges.single().isCycle)
        assertFalse(diagram.edges.single().isShortcut)
        assertFalse("Heavy arrow: part of a dependency cycle." in diagram.legend)
        assertFalse(" ==> " in StructureMermaid.render(diagram))
    }

    @Test
    fun `a group pair declared only by tests is omitted or drawn dashed as one line`() {
        val facts = groupedFacts().apply { links.clear() }
        facts.links += listOf(facts.link(0, 14), facts.link(1, 15)).map {
            it.copy(attributes = mapOf("configuration" to "testImplementation"))
        }
        val default = build(facts)
        assertTrue(default.edges.isEmpty())
        assertEquals(1, default.omitted.testOnly)
        val included = build(facts, DiagramRequest(DiagramKind.MODULES, withTests = true))
        assertTrue(included.edges.single().isTest)
        assertEquals(2, included.edges.single().byState.values.sum())
    }

    @Test
    fun `inside groups counts module pairs once and includes test only pairs only on request`() {
        val facts = groupedFacts().apply { links.clear() }
        facts.links += listOf(facts.link(0, 1), facts.link(0, 1, subKind = "jvm-library"))
        facts.links += facts.link(1, 2).copy(attributes = mapOf("configuration" to "testImplementation"))
        assertEquals(1, build(facts).omitted.insideGroups)
        val included = build(facts, DiagramRequest(DiagramKind.MODULES, withTests = true))
        assertEquals(2, included.omitted.insideGroups)
    }

    @Test
    fun `both group boundary counts use distinct requested module pairs`() {
        val facts = openedGroupFacts()
        facts.links += listOf(facts.link(0, 1, subKind = "jvm-library"), facts.link(1, 3, subKind = "jvm-library"))
        facts.links += listOf(facts.link(3, 2), facts.link(2, 0)).map {
            it.copy(attributes = mapOf("configuration" to "testImplementation"))
        }
        val request = DiagramRequest(DiagramKind.MODULES, node = "core")
        val default = build(facts, request)
        assertEquals(1, default.omitted.intoGroup)
        assertEquals(1, default.omitted.outOfGroup)
        val included = build(facts, request.copy(withTests = true))
        assertEquals(2, included.omitted.intoGroup)
        assertEquals(2, included.omitted.outOfGroup)
    }

    @Test
    fun `a budget counts the modules inside dropped group boxes`() {
        val diagram = build(groupedFacts(), DiagramRequest(DiagramKind.MODULES, links = 0))
        assertEquals(41, diagram.omitted.nodes)
        assertTrue("41 modules without a drawn dependency are left out with them." in StructureMermaid.render(diagram))
    }

    @Test
    fun `reason ends never count as dependencies crossing the named group boundary`() {
        val facts = openedGroupFacts()
        facts.links += listOf(facts.link(1, 3, DrawnState.UNRESOLVED), facts.link(2, 3, DrawnState.NOT_ANALYSED))
        val diagram = build(facts, DiagramRequest(DiagramKind.MODULES, node = "core", withUnresolved = true))
        assertEquals(1, diagram.omitted.intoGroup)
        assertEquals(1, diagram.omitted.outOfGroup)
        val reasons = diagram.reasons.map { it.id }.toSet()
        assertEquals(2, diagram.edges.count { it.to in reasons })
    }

    private fun build(facts: DiagramFacts, request: DiagramRequest = DiagramRequest(DiagramKind.MODULES)): Diagram =
        (DiagramBuilder(DiagramGraph(fixture = facts)).build(request) as DiagramResult.Built).diagram
}
