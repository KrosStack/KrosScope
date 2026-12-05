package io.github.krosstack.kscope.diagram.build

import io.github.krosstack.kscope.diagram.Diagram
import io.github.krosstack.kscope.diagram.DiagramKind
import io.github.krosstack.kscope.diagram.DiagramRequest
import io.github.krosstack.kscope.diagram.emit.structure.StructureComments
import io.github.krosstack.kscope.diagram.emit.structure.StructureTitle
import io.github.krosstack.kscope.spi.graph.GraphReader

internal class ComponentsDiagramBuilder {
    fun picture(reader: GraphReader, request: DiagramRequest): StructurePicture? {
        val index = StructureIndex(reader, DiagramKind.COMPONENTS)
        val query = DiagramQuery(reader, index)
        val selection = StructureSelection.choose(index, query.edges, request) ?: return null
        val nodes = index.nodes.filter {
            it.id in selection.nodes
        }.map { it.copy(selected = it.id in selection.selected) }
        val edges = query.edges.filter {
            it.from in selection.nodes &&
                (it.to in selection.nodes || (request.withUnresolved && it.to in query.reasonNodeIds))
        }
        val ordered = StructureEdges.order(edges, nodes.map { it.id } + query.reasons.map { it.id })
        val diagram = StructureCut.reasonsAndGroups(
            Diagram(
                DiagramKind.COMPONENTS,
                "",
                nodes,
                emptyList(),
                ordered,
                query.reasons,
                query.omission(request, selection.nodes),
                emptyList(),
            ),
        )
        val name = index.names.firstOrNull { index.ids[it.first] in selection.selected }?.second
        val subject = name?.let { StructureTitle.nearRepositories(request.depth, it) }
        val title = StructureTitle.of(diagram, subject)
        return StructurePicture(
            diagram.copy(title = title.render(diagram), legend = StructureComments.key(diagram)),
            title,
        )
    }
}
