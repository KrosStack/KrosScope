package io.github.krosstack.kscope.diagram.flow.walk.home

import io.github.krosstack.kscope.diagram.flow.FlowHomeKind
import io.github.krosstack.kscope.diagram.flow.declaringType
import io.github.krosstack.kscope.model.Symbol
import io.github.krosstack.kscope.model.SymbolCategory
import io.github.krosstack.kscope.model.SymbolOrigin

internal data class DeclarationHome(val key: String, val kind: FlowHomeKind)

internal fun declarationHome(symbol: Symbol): DeclarationHome? {
    val owner = if (symbol.kind.category == SymbolCategory.TYPE) symbol.id else declaringType(symbol)?.id
    val file = symbol.declaration?.artifact
    val generator = (symbol.origin as? SymbolOrigin.Generated)?.generator
    return when {
        owner != null -> DeclarationHome(owner.value, FlowHomeKind.TYPE)
        file != null -> DeclarationHome("${file.repository.value}//${file.path.value}", FlowHomeKind.FILE)
        generator != null -> DeclarationHome(generator, FlowHomeKind.GENERATOR)
        else -> null
    }
}
