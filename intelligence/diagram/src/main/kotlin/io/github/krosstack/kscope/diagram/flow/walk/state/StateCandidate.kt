package io.github.krosstack.kscope.diagram.flow.walk.state

import io.github.krosstack.kscope.model.SymbolId

internal data class StateCandidate(val starter: String, val property: SymbolId)
