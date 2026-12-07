package io.github.krosstack.kscope.diagram

import io.github.krosstack.kscope.diagram.build.ComponentsDiagramBuilder
import io.github.krosstack.kscope.diagram.build.ModulesDiagramBuilder
import io.github.krosstack.kscope.diagram.build.StructureCut
import io.github.krosstack.kscope.diagram.build.StructurePicture
import io.github.krosstack.kscope.diagram.flow.FlowRequest
import io.github.krosstack.kscope.diagram.flow.FlowResult
import io.github.krosstack.kscope.diagram.flow.walk.FlowBuilder
import io.github.krosstack.kscope.spi.graph.GraphReader

/** Builds structural pictures or declaration flows from the indexed graph. */
public class DiagramBuilder(private val reader: GraphReader) {
    /** Walks a declaration or type using the flow model. */
    public fun flow(request: FlowRequest): FlowResult = FlowBuilder(reader).build(request)

    /**
     * Builds modules or components; symbol requests must use [flow].
     * @throws IllegalArgumentException if the request selects [DiagramKind.SYMBOL].
     */
    public fun build(request: DiagramRequest): DiagramResult {
        require(request.kind != DiagramKind.SYMBOL) { "Use flow for declaration diagrams." }
        val picture = if (request.kind == DiagramKind.MODULES) {
            ModulesDiagramBuilder().picture(reader, request)
        } else {
            ComponentsDiagramBuilder().picture(reader, request)
        }
        return structure(picture, request)
    }

    private fun structure(picture: StructurePicture?, request: DiagramRequest): DiagramResult =
        picture?.let { StructureCut().apply(it, request) } ?: DiagramResult.NotFound(request.node)
}
