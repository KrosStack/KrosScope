package io.github.krosstack.kscope.service.diagram

import io.github.krosstack.kscope.diagram.DiagramBuilder
import io.github.krosstack.kscope.diagram.flow.FlowRequest
import io.github.krosstack.kscope.diagram.flow.FlowResult
import io.github.krosstack.kscope.service.KrosScope
import io.github.krosstack.kscope.service.QueryStages
import io.github.krosstack.kscope.service.stage

public fun KrosScope.flow(request: FlowRequest): FlowResult {
    memory.load()
    return progress.stage(QueryStages.DIAGRAM) {
        DiagramBuilder(graph()).flow(request)
    }
}
