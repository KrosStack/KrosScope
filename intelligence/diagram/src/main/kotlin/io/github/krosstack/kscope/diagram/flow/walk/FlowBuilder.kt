package io.github.krosstack.kscope.diagram.flow.walk

import io.github.krosstack.kscope.diagram.flow.Flow
import io.github.krosstack.kscope.diagram.flow.FlowKind
import io.github.krosstack.kscope.diagram.flow.FlowRequest
import io.github.krosstack.kscope.diagram.flow.FlowResult
import io.github.krosstack.kscope.diagram.flow.flowKind
import io.github.krosstack.kscope.diagram.flow.read.READER_CALL_BUDGET
import io.github.krosstack.kscope.diagram.flow.walk.state.StateReturn
import io.github.krosstack.kscope.diagram.flow.walk.type.TypeWalk
import io.github.krosstack.kscope.model.Symbol
import io.github.krosstack.kscope.spi.graph.GraphReader

internal class FlowBuilder(source: GraphReader, limit: Int = READER_CALL_BUDGET) {
    private val reader = FlowReader(source, limit)

    fun build(request: FlowRequest): FlowResult {
        val selection = FlowSelection(reader)
        val candidates = selection.candidates(request.symbol)
        return selection.refusal(request.symbol, candidates) ?: FlowResult.Built(build(candidates.single(), request))
    }

    private fun build(symbol: Symbol, request: FlowRequest): Flow {
        val places = FlowPlaces(reader)
        val steps = StepReader(reader, places)
        val kind = checkNotNull(flowKind(symbol))
        val isType = kind == FlowKind.TYPE
        val graph = if (isType) {
            TypeWalk(reader, places, steps).walk(symbol, request)
        } else {
            DeclarationWalk(reader, steps, places, request).walk(symbol)
        }
        val state = if (request.withState && !isType) StateReturn(reader, places, steps).read(graph) else null
        val counts = graph.counts.copy(isCutByReadLimit = reader.exhausted)
        return FlowAssembly().build(graph.copy(counts = counts), kind, state)
    }
}
