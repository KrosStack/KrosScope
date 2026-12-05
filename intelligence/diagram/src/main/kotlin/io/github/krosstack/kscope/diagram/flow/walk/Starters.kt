package io.github.krosstack.kscope.diagram.flow.walk

import io.github.krosstack.kscope.model.SymbolId

internal data class Starters(val drawn: List<Starter>, val tests: Set<SymbolId>, val more: Set<SymbolId>)
