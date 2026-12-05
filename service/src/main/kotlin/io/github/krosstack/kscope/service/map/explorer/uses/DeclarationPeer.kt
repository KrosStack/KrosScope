package io.github.krosstack.kscope.service.map.explorer.uses

import io.github.krosstack.kscope.model.RelationKind
import io.github.krosstack.kscope.model.SymbolId
import io.github.krosstack.kscope.service.map.explorer.declaration.ExplorerDeclaration

internal class DeclarationPeer(val id: SymbolId, val declaration: ExplorerDeclaration?) {
    val kinds = linkedMapOf<RelationKind, Int>()
    val weight: Int get() = kinds.values.sum()
    val uses: Int get() = kinds.filterKeys { it in USE_KINDS }.values.sum()

    fun record(kind: RelationKind) {
        kinds[kind] = kinds.getOrDefault(kind, 0) + 1
    }

    private companion object {
        val USE_KINDS = setOf(RelationKind.CALLS, RelationKind.REFERENCES, RelationKind.TYPE_USES)
    }
}
