package io.github.krosstack.kscope.service.map.explorer.link

import io.github.krosstack.kscope.model.NodeRef
import io.github.krosstack.kscope.model.RelationKind
import io.github.krosstack.kscope.model.Relationship
import io.github.krosstack.kscope.model.SymbolCategory
import io.github.krosstack.kscope.service.map.MapData
import io.github.krosstack.kscope.service.map.explorer.declaration.ExplorerDeclaration
import io.github.krosstack.kscope.service.map.explorer.declaration.ExplorerDeclarations

internal class DeclarationLinks(
    private val data: MapData,
    private val declarations: ExplorerDeclarations,
    private val snapshotLinks: SnapshotLinks,
) {
    private val positions = data.index.symbols.positions
    private val owned = declarations.all.groupBy { owner(it)?.symbol?.id?.value }

    fun outgoing(ids: Set<String>): Sequence<Relationship> = links(ids, snapshotLinks::outgoing)

    fun incoming(ids: Set<String>): Sequence<Relationship> = links(ids, snapshotLinks::incoming)

    fun members(id: String): List<ExplorerDeclaration> = owned[id].orEmpty()

    fun owner(declaration: ExplorerDeclaration): ExplorerDeclaration? =
        declaration.owner?.value?.let(declarations.byId::get)

    fun within(declaration: ExplorerDeclaration): Set<String> {
        val ids = linkedSetOf(declaration.symbol.id.value)
        val pending = ArrayDeque<String>()
        if (declaration.symbol.kind.category == SymbolCategory.TYPE) pending.add(declaration.symbol.id.value)
        while (pending.isNotEmpty()) {
            members(pending.removeFirst()).forEach { member ->
                if (ids.add(member.symbol.id.value)) pending.add(member.symbol.id.value)
            }
        }
        return ids
    }

    private fun links(ids: Set<String>, read: (NodeRef) -> Sequence<Relationship>): Sequence<Relationship> =
        ids.asSequence()
            .mapNotNull(positions::get)
            .flatMap { read(NodeRef.OfSymbol(data.symbols[it].id)) }
            .filter { it.kind != RelationKind.CONTAINS }
}
