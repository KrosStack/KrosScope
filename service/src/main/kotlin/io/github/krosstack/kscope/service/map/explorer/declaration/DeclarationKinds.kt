package io.github.krosstack.kscope.service.map.explorer.declaration

import io.github.krosstack.kscope.diagram.flow.FlowKind
import io.github.krosstack.kscope.diagram.flow.flowKind
import io.github.krosstack.kscope.model.Symbol

internal fun flowTabs(symbol: Symbol): List<String> = when (flowKind(symbol)) {
    FlowKind.TYPE -> listOf("flow")
    FlowKind.DECLARATION -> listOf("flow", "sequence")
    null -> emptyList()
}
