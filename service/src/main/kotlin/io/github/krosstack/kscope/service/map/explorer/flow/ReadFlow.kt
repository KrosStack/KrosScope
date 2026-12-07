package io.github.krosstack.kscope.service.map.explorer.flow

import io.github.krosstack.kscope.diagram.DiagramBuilder
import io.github.krosstack.kscope.diagram.flow.Flow
import io.github.krosstack.kscope.diagram.flow.FlowRequest
import io.github.krosstack.kscope.diagram.flow.FlowResult
import io.github.krosstack.kscope.service.map.explorer.ExplorerIndex
import io.github.krosstack.kscope.service.map.explorer.SnapshotGraph
import io.github.krosstack.kscope.service.map.explorer.declaration.declarationAt

internal fun ExplorerIndex.readFlow(node: String, request: FlowRequest): Flow? {
    val declaration = declarationAt(node, request.symbol)
    return declaration?.let { (DiagramBuilder(SnapshotGraph(this)).flow(request) as? FlowResult.Built)?.flow }
}
