package io.github.krosstack.kscope.diagram.build

import io.github.krosstack.kscope.diagram.Diagram
import io.github.krosstack.kscope.diagram.DiagramBuilder
import io.github.krosstack.kscope.diagram.DiagramFacts
import io.github.krosstack.kscope.diagram.DiagramGraph
import io.github.krosstack.kscope.diagram.DiagramKind
import io.github.krosstack.kscope.diagram.DiagramRequest
import io.github.krosstack.kscope.diagram.DiagramResult
import io.github.krosstack.kscope.diagram.moduleFacts
import io.github.krosstack.kscope.model.Certainty
import io.github.krosstack.kscope.model.EvidenceClass
import io.github.krosstack.kscope.model.Scope
import io.github.krosstack.kscope.model.SourceSet
import io.github.krosstack.kscope.model.SourceSetId
import io.github.krosstack.kscope.model.SourceSetRole
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

internal class ModuleScopeTest {
    @Test
    fun `a named module selects itself and reaches production pairs in either direction at depths zero one and two`() {
        val facts = moduleFacts(":a", ":b", ":c", ":d")
        facts.links += listOf(facts.link(0, 1), facts.link(1, 2), facts.link(3, 2))
        for ((depth, expected) in listOf(0 to listOf(":a"), 1 to listOf(":a", ":b"), 2 to listOf(":a", ":b", ":c"))) {
            val diagram = build(facts, DiagramRequest(DiagramKind.MODULES, node = ":a", depth = depth))
            assertEquals(expected, diagram.nodes.map { it.label })
            assertEquals(listOf(":a"), diagram.nodes.filter { it.selected }.map { it.label })
        }
        assertEquals(
            listOf(":b", ":c", ":d"),
            build(facts, DiagramRequest(DiagramKind.MODULES, node = ":c")).nodes.map { it.label },
        )
    }

    @Test
    fun `a module id resolves to its path in the title`() {
        val facts = moduleFacts(":a")
        val diagram = build(facts, DiagramRequest(DiagramKind.MODULES, node = facts.modules.single().id.value))
        assertEquals("Modules within 1 step of :a: 1 module, 0 dependencies", diagram.title)
    }

    @Test
    fun `test only pairs are traversed only when tests are requested`() {
        val facts = moduleFacts(":a", ":test")
        facts.links += facts.link(0, 1).copy(attributes = mapOf("configuration" to "androidTestImplementation"))
        val request = DiagramRequest(DiagramKind.MODULES, node = ":a")
        assertEquals(listOf(":a"), build(facts, request).nodes.map { it.label })
        val included = build(facts, request.copy(withTests = true))
        assertEquals(listOf(":a", ":test"), included.nodes.map { it.label })
        assertTrue(included.edges.single().isTest)
    }

    @Test
    fun `shortcuts are decided inside the requested picture`() {
        val facts = moduleFacts(":a", ":b", ":c", ":d")
        facts.links += listOf(facts.link(0, 1), facts.link(1, 2), facts.link(2, 3), facts.link(0, 3))
        assertEquals(1, build(facts).omitted.shortcuts)
        val diagram = build(facts, DiagramRequest(DiagramKind.MODULES, node = ":a", depth = 1))
        assertEquals(0, diagram.omitted.shortcuts)
        assertEquals(2, diagram.edges.size)
    }

    @Test
    fun `test only lines make neither cycles nor production shortcuts`() {
        val facts = moduleFacts(":a", ":b", ":c")
        facts.links += listOf(facts.link(0, 1), facts.link(0, 2), facts.link(1, 2), facts.link(2, 0))
        facts.links[2] = facts.links[2].copy(attributes = mapOf("configuration" to "testImplementation"))
        facts.links[3] = facts.links[3].copy(attributes = mapOf("configuration" to "testFixturesApi"))
        val diagram = build(facts, DiagramRequest(DiagramKind.MODULES, withTests = true))
        assertEquals(0, diagram.omitted.shortcuts)
        assertFalse(diagram.edges.any { it.isCycle || it.isShortcut })
        assertEquals(2, diagram.edges.count { it.isTest })
    }

    @Test
    fun `source set roles override a configuration and classify real dependency shapes`() {
        val facts = moduleFacts(":a", ":b")
        val sourceSet = SourceSet(
            SourceSetId("alpha//:a/test"), facts.modules[0].id, "test",
            SourceSetRole.UNIT_TEST, emptyList(), emptyList(), emptyList(), emptyList(),
            EvidenceClass.BUILD_MODEL, Certainty.EXACT,
        )
        facts.sourceSets += sourceSet
        facts.links += facts.link(0, 1).copy(scope = Scope(sourceSet = sourceSet.id))
        assertEquals(1, build(facts).omitted.testOnly)
        assertTrue(build(facts, DiagramRequest(DiagramKind.MODULES, withTests = true)).edges.single().isTest)
    }

    @Test
    fun `a reason box never becomes a bridge in the module neighbourhood`() {
        val diagram = (
            DiagramBuilder(DiagramGraph()).build(
                DiagramRequest(DiagramKind.MODULES, node = ":module4", depth = 2, withUnresolved = true),
            ) as DiagramResult.Built
            ).diagram
        assertEquals(setOf(":module4", ":module9"), diagram.nodes.map { it.label }.toSet())
    }

    @Test
    fun `parallel exits from one cycle are retained when no other part covers them`() {
        val facts = moduleFacts(":a", ":b", ":c")
        facts.links += listOf(facts.link(0, 1), facts.link(1, 0), facts.link(0, 2), facts.link(1, 2))
        val diagram = build(facts)
        assertEquals(4, diagram.edges.size)
        assertEquals(0, diagram.omitted.shortcuts)
        assertEquals(2, diagram.edges.count { it.isCycle })
    }

    private fun build(facts: DiagramFacts, request: DiagramRequest = DiagramRequest(DiagramKind.MODULES)): Diagram =
        (DiagramBuilder(DiagramGraph(fixture = facts)).build(request) as DiagramResult.Built).diagram
}
