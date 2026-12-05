package io.github.krosstack.kscope.diagram.flow.walk

import io.github.krosstack.kscope.diagram.flow.Flow
import io.github.krosstack.kscope.diagram.flow.FlowKind
import io.github.krosstack.kscope.diagram.flow.FlowState
import io.github.krosstack.kscope.diagram.flow.name.declarationName
import io.github.krosstack.kscope.diagram.flow.name.parameterSuffixes
import io.github.krosstack.kscope.diagram.flow.walk.layout.FlowLayout
import io.github.krosstack.kscope.diagram.flow.walk.order.FlowOrder
import io.github.krosstack.kscope.diagram.flow.walk.state.StateAddition

internal class FlowAssembly {
    fun build(graph: WalkGraph, kind: FlowKind, state: StateAddition?): Flow {
        val all = graph.boxes + state?.boxes.orEmpty()
        val arrows = graph.arrows + state?.arrows.orEmpty()
        val layout = FlowLayout(all, arrows)
        val names = all.map { declarationName(it.declaration).copy(owner = it.box.home) }
        val suffixes = if (kind == FlowKind.DECLARATION) parameterSuffixes(names) else List(all.size) { "" }
        val boxes = layout.boxes().mapIndexed { index, box ->
            box.copy(suffix = suffixes[index].takeIf { it.isNotEmpty() })
        }
        val mainKeys = graph.boxes.map { it.box.key }.toSet()
        return Flow(
            kind,
            graph.root,
            layout.bands,
            boxes.filter { it.key in mainKeys },
            graph.arrows.map { it.arrow },
            FlowOrder(graph).steps(),
            graph.counts.copy(
                stateProperties = state?.properties ?: 0,
                stateNotDrawn = state?.notDrawn ?: 0,
                stateNotSearched = state?.notSearched ?: 0,
            ),
            state?.let { added ->
                FlowState(boxes.filterNot { it.key in mainKeys }, added.arrows.map { edge -> edge.arrow })
            },
        )
    }
}
