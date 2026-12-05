package io.github.krosstack.kscope.diagram.flow.walk.type

import io.github.krosstack.kscope.model.Symbol
import io.github.krosstack.kscope.model.SymbolId

internal data class TypeOwner(val id: SymbolId, val name: String, val symbol: Symbol?)
