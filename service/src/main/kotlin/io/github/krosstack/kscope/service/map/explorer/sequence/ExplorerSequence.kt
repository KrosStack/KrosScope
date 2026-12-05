package io.github.krosstack.kscope.service.map.explorer.sequence

import io.github.krosstack.kscope.diagram.flow.FlowKind
import io.github.krosstack.kscope.diagram.flow.FlowRequest
import io.github.krosstack.kscope.diagram.flow.flowKind
import io.github.krosstack.kscope.service.map.WorkspaceMap
import io.github.krosstack.kscope.service.map.explorer.declaration.declarationAt
import io.github.krosstack.kscope.service.map.explorer.flow.readFlow
import kotlinx.serialization.Serializable

@Serializable
public data class ExplorerSequence(
    public val title: String,
    public val participants: List<SequenceParticipant>,
    public val steps: List<SequenceStep>,
    public val notes: List<String> = emptyList(),
)

public fun WorkspaceMap.explorerSequence(node: String, symbol: String? = null): ExplorerSequence? {
    val declaration = symbol?.let { explorer.declarationAt(node, it) }
    if (declaration == null || flowKind(declaration.symbol) != FlowKind.DECLARATION) return null
    val flow = explorer.readFlow(node, FlowRequest(declaration.symbol.id.value))
    return flow?.let { SequenceAnswerBuilder(explorer).build(it) }
}
