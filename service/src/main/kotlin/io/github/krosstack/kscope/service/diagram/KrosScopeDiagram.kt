package io.github.krosstack.kscope.service.diagram

import io.github.krosstack.kscope.diagram.DiagramBuilder
import io.github.krosstack.kscope.diagram.DiagramRequest
import io.github.krosstack.kscope.diagram.DiagramResult
import io.github.krosstack.kscope.service.KrosScope
import io.github.krosstack.kscope.service.QueryStages
import io.github.krosstack.kscope.service.stage

/**
 * Draws module dependencies or repository connections from the index for MODULES or COMPONENTS requests.
 * Returns [DiagramResult.NotFound] when no module, repository or group matches the requested node.
 * SYMBOL requests are rejected without looking up the symbol; use [flow] with a FlowRequest for a declaration flow.
 *
 * @throws IllegalArgumentException if the request kind is SYMBOL, even when the symbol is absent.
 */
public fun KrosScope.diagram(request: DiagramRequest): DiagramResult {
    memory.load()
    return progress.stage(QueryStages.DIAGRAM) {
        DiagramBuilder(graph()).build(request)
    }
}
