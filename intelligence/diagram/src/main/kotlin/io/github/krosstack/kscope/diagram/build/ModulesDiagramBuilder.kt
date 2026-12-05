package io.github.krosstack.kscope.diagram.build

import io.github.krosstack.kscope.diagram.Diagram
import io.github.krosstack.kscope.diagram.DiagramEdge
import io.github.krosstack.kscope.diagram.DiagramKind
import io.github.krosstack.kscope.diagram.DiagramRequest
import io.github.krosstack.kscope.diagram.Omission
import io.github.krosstack.kscope.diagram.emit.structure.StructureComments
import io.github.krosstack.kscope.diagram.emit.structure.StructureTitle
import io.github.krosstack.kscope.spi.graph.GraphReader

public class ModulesDiagramBuilder {
    public fun build(reader: GraphReader, request: DiagramRequest): Diagram =
        requireNotNull(picture(reader, request)) { "Unknown diagram node: ${request.node}" }.diagram

    internal fun picture(reader: GraphReader, request: DiagramRequest): StructurePicture? {
        val index = StructureIndex(reader, DiagramKind.MODULES)
        val query = DiagramQuery(reader, index)
        val layout = ModuleLayout(index)
        val selection = StructureSelection.choose(index, query.edges, request) ?: request.node?.let(layout::open)
        return selection?.let { assemble(query, layout, it, request) }
    }

    private fun assemble(
        query: DiagramQuery,
        layout: ModuleLayout,
        selection: StructureSelection,
        request: DiagramRequest,
    ): StructurePicture {
        val collapsed = request.node == null && query.index.modules.size > MOST_MODULES
        val mapping = if (collapsed) layout.collapse() else selection.nodes.associateWith { it }
        val nodes = if (collapsed) {
            layout.boxes()
        } else {
            layout.select(selection)
        }
        val scoped = query.edges.filter {
            it.from in selection.nodes &&
                (it.to in selection.nodes || it.to in query.reasonNodeIds)
        }
        val mapped = scoped.map { it.copy(from = mapping.getValue(it.from), to = mapping[it.to] ?: it.to) }
        val pairs = StructureEdges.merge(mapped.filter { it.from != it.to }, DiagramKind.MODULES)
        val lines = ModuleLines(nodes, pairs, request)
        val omitted = omission(query, selection, request, lines, insideGroups(scoped, mapping, request))
        val groups = if (collapsed) layout.repositoryGroups(nodes) else layout.groups
        val diagram = Diagram(
            DiagramKind.MODULES,
            "",
            nodes,
            groups,
            order(lines.drawn, nodes.map { it.id }, query),
            query.reasons,
            omitted,
            emptyList(),
        )
        val title = StructureTitle.of(diagram, subject(query.index, selection, request))
        return StructurePicture(complete(diagram, title), title)
    }

    private fun insideGroups(edges: List<DiagramEdge>, mapping: Map<String, String>, request: DiagramRequest): Int =
        edges.filter { !it.isTest || request.withTests }
            .filter { mapping[it.from] == mapping[it.to] }.map { it.from to it.to }.toSet().size

    private fun omission(
        query: DiagramQuery,
        selection: StructureSelection,
        request: DiagramRequest,
        lines: ModuleLines,
        insideGroups: Int,
    ): Omission {
        val boundary = boundaryPairs(query, selection, request)
        return query.omission(request, selection.nodes).copy(
            shortcuts = lines.shortcuts,
            testOnly = lines.testOnly,
            insideGroups = insideGroups,
            intoGroup = boundary.count { it.first !in selection.nodes && it.second in selection.nodes },
            outOfGroup = boundary.count { it.first in selection.nodes && it.second !in selection.nodes },
        )
    }

    private fun boundaryPairs(
        query: DiagramQuery,
        selection: StructureSelection,
        request: DiagramRequest,
    ): Set<Pair<String, String>> = query.edges
        .filter { selection.group != null && it.to !in query.reasonNodeIds && (!it.isTest || request.withTests) }
        .map { it.from to it.to }.toSet()

    private fun order(edges: List<DiagramEdge>, ids: List<String>, query: DiagramQuery): List<DiagramEdge> =
        StructureEdges.order(edges, ids + query.reasons.map { it.id })

    private fun complete(diagram: Diagram, title: StructureTitle): Diagram {
        val picture = StructureCut.reasonsAndGroups(diagram)
        return picture.copy(title = title.render(picture), legend = StructureComments.key(picture))
    }

    private fun subject(index: StructureIndex, selection: StructureSelection, request: DiagramRequest): String = when {
        selection.group != null -> selection.group

        request.node != null -> StructureTitle.nearModules(
            request.depth,
            index.names.first { index.ids[it.first] in selection.selected }.second,
        )

        index.repositories.size == 1 -> index.repositories.single().name

        else -> StructureTitle.repositories(index.repositories.size)
    }
}
