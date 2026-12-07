package io.github.krosstack.kscope.diagram

import io.github.krosstack.kscope.model.Certainty
import io.github.krosstack.kscope.model.EvidenceClass
import io.github.krosstack.kscope.model.ModuleId
import io.github.krosstack.kscope.model.NodeRef
import io.github.krosstack.kscope.model.RelationKind
import io.github.krosstack.kscope.model.Relationship
import io.github.krosstack.kscope.model.Resolution
import io.github.krosstack.kscope.model.Scope
import io.github.krosstack.kscope.model.SymbolDescriptor
import io.github.krosstack.kscope.model.SymbolIdentity
import io.github.krosstack.kscope.spi.graph.GraphReader
import io.github.krosstack.kscope.spi.graph.RelationshipQuery
import io.github.krosstack.kscope.spi.graph.WorkspaceStructure
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals

internal class ProjectionOmissionTest {
    private val fixture = DiagramGraph()
    private val modules = fixture.structure().modules
    private val nodes = modules.map { NodeRef.OfModule(it.id) }
    private val library = NodeRef.OfExternal("maven:example:library")

    @Test
    fun `modules count library and non module targets without changing drawn edges`() {
        val target = NodeRef.OfSymbol(
            SymbolIdentity.workspace(ModuleId("alpha//native"), null, SymbolDescriptor().term("target")).toSymbolId(),
        )
        val diagram = build(listOf(link(0, 1), link(nodes[0], library), link(nodes[0], target)))
        assertEquals(1, diagram.edges.size)
        assertEquals(2, diagram.omitted.withoutNode)
        assertEquals(0, diagram.omitted.withinNode)
        assertEquals("2 repositories: 10 modules, 1 dependency", diagram.title)
    }

    @Test
    fun `three modules within one repository count every dependency without an edge`() {
        val structure = fixture.structure().copy(
            repositories = fixture.structure().repositories.take(1),
            buildRoots = fixture.structure().buildRoots.take(1),
            modules = modules.take(3),
        )
        val graph = graph(listOf(link(0, 1), link(1, 2), link(2, 0)), structure)
        val result = DiagramBuilder(graph).build(DiagramRequest(DiagramKind.COMPONENTS)) as DiagramResult.Built
        val diagram = result.diagram
        assertEquals(1, diagram.nodes.size)
        assertEquals(emptyList(), diagram.edges)
        assertEquals(3, diagram.omitted.withinNode)
    }

    @Test
    fun `two repositories draw the boundary and count dependencies inside both`() {
        val diagram = build(listOf(link(0, 1), link(5, 6), link(0, 5)), DiagramKind.COMPONENTS)
        assertEquals(1, diagram.edges.size)
        assertEquals(2, diagram.omitted.withinNode)
    }

    @Test
    fun `narrowing counts missing endpoints only when an existing endpoint is in scope`() {
        val links = listOf(
            link(nodes[0], library),
            link(nodes[5], library),
            link(library, nodes[0]),
            link(library, library),
        )
        for (kind in listOf(DiagramKind.MODULES, DiagramKind.COMPONENTS)) {
            assertEquals(4, build(links, kind).omitted.withoutNode)
            val root = if (kind == DiagramKind.MODULES) ":module0" else "alpha"
            assertEquals(2, build(links, kind, root, depth = 0).omitted.withoutNode)
        }
    }

    @Test
    fun `narrowing counts internal dependencies only in the reached repositories`() {
        val links = listOf(link(0, 1), link(5, 6), link(0, 5))
        assertEquals(1, build(links, DiagramKind.COMPONENTS, "alpha", 0).omitted.withinNode)
        assertEquals(2, build(links, DiagramKind.COMPONENTS, "alpha", 1).omitted.withinNode)
    }

    @Test
    fun `collapsing and cutting the budget preserve both projection counts`() {
        val links = listOf(link(nodes[0], library), link(0, 1), link(0, 5), link(0, 5))
        val diagram = build(links, DiagramKind.COMPONENTS, limit = 0)
        assertEquals(1, diagram.omitted.withoutNode)
        assertEquals(1, diagram.omitted.withinNode)
        assertEquals(1, diagram.omitted.linksByState[DrawnState.EXACT])
    }

    private fun build(
        links: List<Relationship>,
        kind: DiagramKind = DiagramKind.MODULES,
        node: String? = null,
        depth: Int = 1,
        limit: Int = 300,
    ): Diagram {
        val result = DiagramBuilder(graph(links)).build(DiagramRequest(kind, node, depth, limit)) as DiagramResult.Built
        return result.diagram
    }

    private fun graph(links: List<Relationship>, structure: WorkspaceStructure = fixture.structure()): GraphReader =
        object : GraphReader by fixture {
            override fun relationships(query: RelationshipQuery): List<Relationship> = links
            override fun structure(): WorkspaceStructure = structure
        }

    private fun link(from: Int, to: Int): Relationship = link(nodes[from], nodes[to])

    private fun link(from: NodeRef, to: NodeRef): Relationship = Relationship(
        from,
        RelationKind.DEPENDS_ON,
        null,
        Resolution.Resolved(to, Certainty.EXACT),
        EvidenceClass.BUILD_MODEL,
        null,
        Scope(),
    )
}
