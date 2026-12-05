package io.github.krosstack.kscope.service.map.explorer.hierarchy

import io.github.krosstack.kscope.model.NodeRef
import io.github.krosstack.kscope.model.ParsedSymbolId
import io.github.krosstack.kscope.model.SymbolEcosystem
import io.github.krosstack.kscope.model.SymbolId
import io.github.krosstack.kscope.model.SymbolOrigin
import io.github.krosstack.kscope.service.map.explorer.ExplorerIndex
import io.github.krosstack.kscope.service.map.explorer.declaration.ExplorerDeclaration
import io.github.krosstack.kscope.service.map.explorer.link.ExplorerNames
import io.github.krosstack.kscope.service.map.explorer.link.SymbolLabels

internal class HierarchyBoxes(private val index: ExplorerIndex) {
    private val places = index.places

    fun declaration(declaration: ExplorerDeclaration): HierarchyBox = HierarchyBox(
        symbol = declaration.symbol.id.value.takeIf { declaration.branch != null },
        node = declaration.branch?.id,
        name = ExplorerNames.name(declaration),
        role = places.role(declaration),
        where = places.where(declaration),
    )

    fun outside(name: String): HierarchyBox = HierarchyBox(name = name, isOutside = true, icon = "library")

    fun resolved(ref: NodeRef): HierarchyBox? = when (ref) {
        is NodeRef.OfSymbol -> symbol(ref.id)
        is NodeRef.OfExternal -> outside(ref.coordinate)
        else -> null
    }

    private fun symbol(id: SymbolId): HierarchyBox {
        val stored = index.declarations.byId[id.value]
        val parsed = id.identity() as? ParsedSymbolId.Valid
        val isLibrary = stored?.symbol?.origin is SymbolOrigin.Library ||
            parsed?.identity?.ecosystem?.let { it != SymbolEcosystem.GRADLE } == true
        return if (stored != null && !isLibrary) {
            declaration(stored)
        } else {
            val name = if (parsed != null) SymbolLabels(id).name else stored?.let(ExplorerNames::name) ?: id.value
            outside(name)
        }
    }

    companion object {
        val order: Comparator<HierarchyBox> = compareBy(String.CASE_INSENSITIVE_ORDER, HierarchyBox::name)
            .thenBy { it.symbol ?: it.name }.thenBy { it.word }
    }
}
