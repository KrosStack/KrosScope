package io.github.krosstack.kscope.diagram.build

import io.github.krosstack.kscope.diagram.Diagram
import io.github.krosstack.kscope.diagram.DiagramEdge
import io.github.krosstack.kscope.diagram.DiagramFacts
import io.github.krosstack.kscope.diagram.DiagramGraph
import io.github.krosstack.kscope.diagram.DiagramKind
import io.github.krosstack.kscope.diagram.DiagramRequest
import io.github.krosstack.kscope.diagram.DiagramResult
import io.github.krosstack.kscope.diagram.DrawnState
import io.github.krosstack.kscope.diagram.allModuleFacts
import io.github.krosstack.kscope.diagram.emit.structure.StructureComments
import io.github.krosstack.kscope.diagram.emit.structure.StructureMermaid
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

internal class StructureCountsTest {
    @Test
    fun `requested pairs and unresolved declarations are conserved across scopes options and budgets`() {
        val facts = fullFacts()
        for (kind in listOf(DiagramKind.MODULES, DiagramKind.COMPONENTS)) {
            for (request in requests(facts, kind)) {
                assertCounts(facts, request)
            }
        }
        val grouped = fullFacts().apply { repeat(30) { addModule(":extra:unused$it") } }
        requests(grouped, DiagramKind.MODULES).forEach { assertCounts(grouped, it) }
    }

    @Test
    fun `unresolved budget omissions count declarations while the budget sentence counts only pairs`() {
        val facts = fullFacts()
        val request = DiagramRequest(DiagramKind.MODULES, withUnresolved = true, links = 0)
        val picture = requireNotNull(ModulesDiagramBuilder().picture(DiagramGraph(fixture = facts), request))
        val diagram = cut(picture, request)
        assertEquals(6, diagram.omitted.unresolved)
        val comments = StructureComments.counts(diagram)
        assertTrue("6 dependencies could not be resolved and are left out." in comments)
        assertTrue("9 dependencies are left out by the limit of 0 lines (--links)." in comments)
        assertTrue(comments.none { "--unresolved" in it })
        val hidden = request.copy(withUnresolved = false)
        val hiddenDiagram = cut(
            requireNotNull(ModulesDiagramBuilder().picture(DiagramGraph(fixture = facts), hidden)),
            hidden,
        )
        assertTrue(
            "6 dependencies could not be resolved and are left out; --unresolved draws them." in
                StructureComments.counts(hiddenDiagram),
        )
    }

    private fun assertCounts(facts: DiagramFacts, request: DiagramRequest) {
        val reader = DiagramGraph(fixture = facts)
        val picture = picture(facts, request)
        val diagram = cut(picture, request)
        val index = StructureIndex(reader, request.kind)
        val query = DiagramQuery(reader, index)
        val layout = if (request.kind == DiagramKind.MODULES) ModuleLayout(index) else null
        val selection = StructureSelection.choose(index, query.edges, request) ?: request.node?.let {
            layout?.open(it)
        }
        val scope = requireNotNull(selection).nodes
        val mapping = if (picture.title.grouped) requireNotNull(layout).collapse() else scope.associateWith { it }
        val scoped = query.edges.filter { it.from in scope }
        val resolved = scoped.filter { it.to in scope }
        val pairs = pairKeys(resolved.filter { !it.isTest || request.withTests }, mapping, request.kind)
        val nodes = diagram.nodes.map { it.id }.toSet()
        val drawn = diagram.edges.count { it.from in nodes && it.to in nodes }
        val dropped = diagram.omitted.linksByState.filterKeys { it < DrawnState.UNRESOLVED }.values.sum()
        assertEquals(pairs.size, picture.title.connections, request.toString())
        assertEquals(picture.title.connections, drawn + diagram.omitted.shortcuts + dropped, request.toString())
        assertEquals(
            pairKeys(resolved, mapping, request.kind).size,
            drawn + diagram.omitted.shortcuts + diagram.omitted.testOnly + dropped,
            request.toString(),
        )
        val unresolved = scoped.filter { it.to in query.reasonNodeIds }.sumOf { it.byState.values.sum() }
        assertEquals(unresolved, diagram.reasons.sumOf { it.count } + diagram.omitted.unresolved, request.toString())
        assertEquals(picture.title.render(diagram), diagram.title)
        assertTrue(diagram.edges.size <= request.links)
        assertTrue(StructureMermaid.render(diagram).length <= request.characters)
    }

    private fun pairKeys(
        edges: List<DiagramEdge>,
        mapping: Map<String, String>,
        kind: DiagramKind,
    ): Set<Triple<String, String, String>> = edges.map {
        Triple(mapping.getValue(it.from), mapping.getValue(it.to), if (kind == DiagramKind.COMPONENTS) it.label else "")
    }.filter { it.first != it.second }.toSet()

    private fun requests(facts: DiagramFacts, kind: DiagramKind): List<DiagramRequest> {
        val plain = DiagramRequest(kind)
        val all = plain.copy(withTests = true, withShortcuts = true, withUnresolved = true)
        val node = if (kind == DiagramKind.MODULES) facts.modules[3].id.value else facts.repos[0].id.value
        val full = picture(facts, all)
        return listOf(
            plain,
            plain.copy(withTests = true),
            plain.copy(withShortcuts = true),
            plain.copy(withUnresolved = true),
            all,
            all.copy(node = node, depth = 0),
            all.copy(node = node, depth = 1),
            all.copy(node = node, depth = 2),
            all.copy(links = 0),
            all.copy(links = 1),
            all.copy(links = 3),
            all.copy(characters = StructureMermaid.render(full.diagram).length - 1),
        ) + if (kind == DiagramKind.MODULES) listOf(all.copy(node = "core")) else emptyList()
    }

    private fun picture(facts: DiagramFacts, request: DiagramRequest): StructurePicture {
        val reader = DiagramGraph(fixture = facts)
        return requireNotNull(
            if (request.kind == DiagramKind.MODULES) {
                ModulesDiagramBuilder().picture(reader, request)
            } else {
                ComponentsDiagramBuilder().picture(reader, request)
            },
        )
    }

    private fun fullFacts(): DiagramFacts = allModuleFacts().apply {
        for (position in 0 until 10) {
            val group = if (position < 5) "core" else "feature"
            modules[position] = modules[position].copy(path = ":$group:module$position")
        }
        links += link(3, 4, DrawnState.UNRESOLVED, subKind = "jvm-library")
    }

    private fun cut(picture: StructurePicture, request: DiagramRequest): Diagram =
        (StructureCut().apply(picture, request) as DiagramResult.Built).diagram
}
