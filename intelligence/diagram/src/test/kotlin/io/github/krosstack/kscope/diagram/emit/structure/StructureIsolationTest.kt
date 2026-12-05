package io.github.krosstack.kscope.diagram.emit.structure

import io.github.krosstack.kscope.diagram.Diagram
import io.github.krosstack.kscope.diagram.DiagramBuilder
import io.github.krosstack.kscope.diagram.DiagramFacts
import io.github.krosstack.kscope.diagram.DiagramGraph
import io.github.krosstack.kscope.diagram.DiagramKind
import io.github.krosstack.kscope.diagram.DiagramRequest
import io.github.krosstack.kscope.diagram.DiagramResult
import io.github.krosstack.kscope.diagram.moduleFacts
import io.github.krosstack.kscope.model.BuildRootId
import io.github.krosstack.kscope.model.RepositoryId
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

internal class StructureIsolationTest {
    @Test
    fun `one repository without connections stands plain in both formats`() {
        val diagram = build(moduleFacts(":app"), DiagramRequest(DiagramKind.COMPONENTS))
        assertEquals(1, diagram.nodes.size)
        assertTrue(diagram.edges.isEmpty())
        assertGolden("components-alone.mmd", StructureMermaid.render(diagram))
        assertGolden("components-alone.dot", StructureDot.render(diagram))
    }

    @Test
    fun `an opened group without dependencies keeps all nineteen modules in its group`() {
        val facts = moduleFacts()
        for (position in 1..19) facts.addModule(":ui:m${position.toString().padStart(2, '0')}")
        val diagram = build(facts, DiagramRequest(DiagramKind.MODULES, node = "ui"))
        assertEquals(19, diagram.nodes.size)
        assertTrue(diagram.edges.isEmpty())
        assertGolden("modules-disconnected.mmd", StructureMermaid.render(diagram))
        assertGolden("modules-disconnected.dot", StructureDot.render(diagram))
    }

    @Test
    fun `a mixed picture still separates isolated boxes from connected boxes in both kinds`() {
        val facts = moduleFacts(":app", ":core:used", ":core:alone")
        facts.links += facts.link(0, 1)
        val modules = build(facts, DiagramRequest(DiagramKind.MODULES))
        val components = build(componentFacts(), DiagramRequest(DiagramKind.COMPONENTS))
        for ((diagram, label) in listOf(modules to ":core:alone", components to "gamma")) {
            val mermaid = StructureMermaid.render(diagram)
            assertTrue("subgraph none[\"not connected\"]" in mermaid)
            assertFalse(label in mermaid.substringBefore("subgraph none"))
            assertTrue(label in mermaid.substringAfter("subgraph none"))
            val isolated = diagram.nodes.single { it.label == label }
            assertTrue("${diagram.edges.single().to} ~~~ ${isolated.id}" in mermaid)
            val dot = StructureDot.render(diagram)
            assertTrue("subgraph cluster_none" in dot)
            assertFalse(label in dot.substringBefore("subgraph cluster_none"))
            assertTrue(label in dot.substringAfter("subgraph cluster_none"))
            assertTrue("${diagram.edges.single().to} -> ${isolated.id} [style=invis];" in dot)
        }
    }

    private fun componentFacts(): DiagramFacts = DiagramFacts().apply {
        clear()
        val repository = repos.first().copy(id = RepositoryId("gamma"), name = "gamma")
        repos += repository
        roots += roots.first().copy(id = BuildRootId("gamma//"), repository = repository.id)
        addModule(":app")
        addModule(":library", repository = 1)
        addModule(":alone", repository = 2)
        links += link(0, 1)
    }

    private fun assertGolden(name: String, actual: String) {
        assertFalse("not connected" in actual)
        assertEquals(requireNotNull(javaClass.getResource("/$name")).readText(), actual)
    }

    private fun build(facts: DiagramFacts, request: DiagramRequest): Diagram =
        (DiagramBuilder(DiagramGraph(fixture = facts)).build(request) as DiagramResult.Built).diagram
}
