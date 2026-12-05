package io.github.krosstack.kscope.service.map.explorer.link

import io.github.krosstack.kscope.diagram.flow.FlowHomeKind
import io.github.krosstack.kscope.model.SymbolOrigin
import io.github.krosstack.kscope.service.map.explorer.ExplorerIndex
import io.github.krosstack.kscope.service.map.explorer.declaration.ExplorerDeclaration

internal data class DeclarationPlace(val node: String, val symbol: String?)

internal fun ExplorerDeclaration.place(): DeclarationPlace? = branch?.let { DeclarationPlace(it.id, symbol.id.value) }

internal fun ExplorerDeclaration.isProject(): Boolean = symbol.origin !is SymbolOrigin.Library

internal fun ExplorerDeclaration.projectPlace(): DeclarationPlace? = takeIf { it.isProject() }?.place()

internal fun ExplorerIndex.projectHomePlace(key: String?, kind: FlowHomeKind?): DeclarationPlace? {
    if (key == null) return null
    return when (kind) {
        FlowHomeKind.TYPE -> declarations.byId[key]?.projectPlace()
        FlowHomeKind.FILE -> tree.nodes["f:$key"]?.takeIf { it.kind == "file" }?.let { DeclarationPlace(it.id, null) }
        FlowHomeKind.GENERATOR, null -> null
    }
}
