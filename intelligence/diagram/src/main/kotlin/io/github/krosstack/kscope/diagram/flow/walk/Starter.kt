package io.github.krosstack.kscope.diagram.flow.walk

import io.github.krosstack.kscope.diagram.flow.FlowStepKind
import io.github.krosstack.kscope.model.Symbol
import io.github.krosstack.kscope.model.SymbolId

internal data class Starter(val symbol: Symbol, val how: FlowStepKind, val sources: Set<SymbolId>)
