package io.github.krosstack.kscope.diagram.flow.walk

import io.github.krosstack.kscope.diagram.flow.declaringType
import io.github.krosstack.kscope.model.NodeRef
import io.github.krosstack.kscope.model.Symbol
import io.github.krosstack.kscope.model.SymbolCategory

internal fun flowHome(symbol: Symbol): NodeRef {
    val owner = if (symbol.kind.category == SymbolCategory.TYPE) {
        symbol.id
    } else {
        declaringType(symbol)?.id
    }
    return owner?.let { NodeRef.OfSymbol(it) }
        ?: symbol.declaration?.artifact?.let { NodeRef.OfArtifact(it) }
        ?: NodeRef.OfSymbol(symbol.id)
}
