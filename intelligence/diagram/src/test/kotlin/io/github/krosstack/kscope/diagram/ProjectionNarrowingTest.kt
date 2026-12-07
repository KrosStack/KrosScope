package io.github.krosstack.kscope.diagram

import io.github.krosstack.kscope.model.Certainty
import io.github.krosstack.kscope.model.EvidenceClass
import io.github.krosstack.kscope.model.NodeRef
import io.github.krosstack.kscope.model.ReasonCode
import io.github.krosstack.kscope.model.RelationKind
import io.github.krosstack.kscope.model.Relationship
import io.github.krosstack.kscope.model.Resolution
import io.github.krosstack.kscope.model.Scope
import io.github.krosstack.kscope.spi.graph.GraphReader
import io.github.krosstack.kscope.spi.graph.RelationshipQuery
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals

internal class ProjectionNarrowingTest {
    private val fixture = DiagramGraph()
    private val nodes = fixture.structure().modules.map { NodeRef.OfModule(it.id) }
    private val library = NodeRef.OfExternal("maven:example:library")

    @Test
    fun `modules narrowed to a node ignore a link that only shares a reason with its unresolved dependency`() {
        val own = unresolved(nodes[3], "missing-target")
        val unrelated = unresolved(library, "missing-target")
        val alone = build(listOf(own), DiagramKind.MODULES, ":module3")
        val both = build(listOf(own, unrelated), DiagramKind.MODULES, ":module3")
        assertEquals(0, alone.omitted.withoutNode)
        assertEquals(0, both.omitted.withoutNode)
        assertEquals(alone.title, both.title)
        assertEquals("Modules within 1 step of :module3: 1 module, 0 dependencies", both.title)
    }

    @Test
    fun `components narrowed to a node ignore a link that only shares a reason with its unresolved dependency`() {
        val own = unresolved(nodes[3], "missing-target")
        val unrelated = unresolved(library, "missing-target")
        val alone = build(listOf(own), DiagramKind.COMPONENTS, "alpha")
        val both = build(listOf(own, unrelated), DiagramKind.COMPONENTS, "alpha")
        assertEquals(0, both.omitted.withoutNode)
        assertEquals(alone.title, both.title)
    }

    @Test
    fun `narrowing still counts a link from an in scope module to a library`() {
        val links = listOf(unresolved(nodes[3], "missing-target"), link(nodes[3], library), link(library, library))
        val diagram = build(links, DiagramKind.MODULES, ":module3")
        assertEquals(1, diagram.omitted.withoutNode)
        assertEquals(0, diagram.omitted.withinNode)
        assertEquals(2, build(links, DiagramKind.MODULES).omitted.withoutNode)
    }

    private fun build(links: List<Relationship>, kind: DiagramKind, node: String? = null): Diagram {
        val graph = object : GraphReader by fixture {
            override fun relationships(query: RelationshipQuery): List<Relationship> = links
        }
        return (DiagramBuilder(graph).build(DiagramRequest(kind, node, 1, 300)) as DiagramResult.Built).diagram
    }

    private fun link(from: NodeRef, to: NodeRef): Relationship =
        relationship(from, Resolution.Resolved(to, Certainty.EXACT))

    private fun unresolved(from: NodeRef, reason: String): Relationship =
        relationship(from, Resolution.Unresolved("hint", ReasonCode(reason)))

    private fun relationship(from: NodeRef, resolution: Resolution): Relationship = Relationship(
        from,
        RelationKind.DEPENDS_ON,
        null,
        resolution,
        EvidenceClass.BUILD_MODEL,
        null,
        Scope(),
    )
}
