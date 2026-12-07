package io.github.krosstack.kscope.cli.diagram

import com.github.ajalt.clikt.core.UsageError
import io.github.krosstack.kscope.diagram.flow.FlowRequest
import io.github.krosstack.kscope.diagram.flow.FlowResult

/**
 * Walks once when the requested cap fits. Otherwise tries descending caps, using at most `--boxes`
 * walks in total. Source length is not monotone in the cap because omission text can grow,
 * so binary search cannot find the largest fitting cap or the true minimum length.
 * A walk drawing fewer boxes than its cap skips the equivalent caps down to its drawn box count.
 * The walk owns omissions, aggregation and ordered steps; each candidate is rebuilt from its request.
 */
internal class FlowBudget(private val characters: Int, private val form: DiagramForm) {
    fun read(request: FlowRequest, build: (FlowRequest) -> FlowResult): FlowResult {
        var cap = request.boxes
        var minimum = Int.MAX_VALUE
        while (cap >= 1) {
            val result = build(request.copy(boxes = cap))
            if (result !is FlowResult.Built) return result
            val size = form.mermaid(result.flow).length
            if (size <= characters) return result
            minimum = minOf(minimum, size)
            cap = minOf(cap, result.flow.boxes.size) - 1
        }
        throw UsageError(DiagramMessages.tooSmall(characters, minimum))
    }
}
