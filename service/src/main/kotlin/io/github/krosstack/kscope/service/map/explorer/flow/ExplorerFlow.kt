package io.github.krosstack.kscope.service.map.explorer.flow

import io.github.krosstack.kscope.diagram.flow.FlowKind
import io.github.krosstack.kscope.diagram.flow.FlowRequest
import io.github.krosstack.kscope.service.map.WorkspaceMap
import io.github.krosstack.kscope.service.map.explorer.link.ExplorerChip
import kotlinx.serialization.Serializable

/** A flow picture with ready-to-print annotations and any switch to add returning state. */
@Serializable
public data class ExplorerFlow(
    public val kind: FlowKind,
    public val title: String,
    public val bands: List<FlowBand>,
    public val boxes: List<FlowBox>,
    public val arrows: List<FlowArrow>,
    public val notes: List<String> = emptyList(),
    public val chips: List<ExplorerChip> = emptyList(),
)

/** Returns the selected declaration flow and the switch for the returning state when it adds boxes or arrows. */
public fun WorkspaceMap.explorerFlow(node: String, symbol: String? = null): ExplorerFlow? {
    val flow = symbol?.let { explorer.readFlow(node, FlowRequest(it)) }
    return flow?.let {
        val state = if (it.kind == FlowKind.DECLARATION) {
            explorer.readFlow(node, FlowRequest(checkNotNull(symbol), withState = true))
        } else {
            null
        }
        FlowAnswerBuilder(explorer).build(it, state ?: it)
    }
}

/** Returns the selected flow with every retained returning-state box already included. */
public fun WorkspaceMap.explorerFlowWithState(node: String, symbol: String? = null): ExplorerFlow? {
    val flow = symbol?.let { explorer.readFlow(node, FlowRequest(it, withState = true)) }
    return flow?.let { FlowAnswerBuilder(explorer).build(it) }
}
