package io.github.krosstack.kscope.service.map.explorer.uses

import io.github.krosstack.kscope.diagram.flow.name.LibraryDeclaration
import io.github.krosstack.kscope.diagram.relation.relationCount
import io.github.krosstack.kscope.model.NodeRef
import io.github.krosstack.kscope.model.RelationKind
import io.github.krosstack.kscope.model.Relationship
import io.github.krosstack.kscope.model.Resolution
import io.github.krosstack.kscope.model.SymbolCategory
import io.github.krosstack.kscope.service.map.explorer.ExplorerIndex
import io.github.krosstack.kscope.service.map.explorer.declaration.ExplorerDeclaration
import io.github.krosstack.kscope.service.map.explorer.link.LinkDirection
import io.github.krosstack.kscope.service.map.explorer.link.countNumber

internal class DeclarationPeers(private val index: ExplorerIndex, private val selection: ExplorerDeclaration) {
    private val ids = index.links.within(selection)

    fun outgoing(): List<DeclarationPeer> = collect(index.links.outgoing(ids), LinkDirection.OUTGOING)

    fun incoming(): List<DeclarationPeer> = collect(index.links.incoming(ids), LinkDirection.INCOMING)

    fun outside(): UsesOutside? {
        val counts = index.links.outgoing(ids).filter { it.kind in OPEN_KINDS }.mapNotNull { hint(it.resolution) }
            .filter { it.isNotBlank() }.groupingBy { it }.eachCount()
        val names = counts.entries.sortedWith(
            compareByDescending<Map.Entry<String, Int>> { it.value }
                .thenBy(String.CASE_INSENSITIVE_ORDER) { it.key }.thenBy { it.key },
        ).map { OutsideName(it.key, relationCount(it.value, "use")) }
        return names.takeIf { it.isNotEmpty() }?.let {
            UsesOutside("+${countNumber(counts.values.sum())} outside", it)
        }
    }

    private fun collect(links: Sequence<Relationship>, direction: LinkDirection): List<DeclarationPeer> {
        val peers = linkedMapOf<String, DeclarationPeer>()
        links.filter { it.kind in USED_KINDS }.forEach { link ->
            val ref = when (direction) {
                LinkDirection.INCOMING -> link.from
                LinkDirection.OUTGOING -> (link.resolution as? Resolution.Resolved)?.target
            }
            peer(ref)?.let { target ->
                peers.getOrPut(target.id.value) { target }.record(link.kind)
            }
        }
        return peers.values.toList()
    }

    private fun peer(ref: NodeRef?): DeclarationPeer? {
        val id = (ref as? NodeRef.OfSymbol)?.id?.takeIf { it.value !in ids } ?: return null
        val declaration = index.declarations.byId[id.value]
        val library = if (declaration == null) LibraryDeclaration(id) else null
        val lift = shouldLift(declaration, library)
        val target = if (lift) {
            declaration?.let(index.links::owner) ?: declaration
        } else {
            declaration
        }
        val targetId = target?.symbol?.id ?: library?.owner?.takeIf { lift } ?: id
        return DeclarationPeer(targetId, target).takeIf { targetId.value !in ids }
    }

    private fun shouldLift(declaration: ExplorerDeclaration?, library: LibraryDeclaration?): Boolean {
        val isType = declaration?.symbol?.kind?.category == SymbolCategory.TYPE || library?.isType == true
        val isConstructor = declaration?.symbol?.kind?.id in CONSTRUCTORS || library?.isConstructor == true
        return !isType && (selection.symbol.kind.category == SymbolCategory.TYPE || isConstructor)
    }

    private fun hint(resolution: Resolution): String? = when (resolution) {
        is Resolution.Resolved -> null
        is Resolution.Unresolved -> resolution.hint
        is Resolution.NotAnalysed -> resolution.hint
    }

    private companion object {
        val CONSTRUCTORS = setOf("kotlin.constructor", "java.constructor")
        val OPEN_KINDS = setOf(
            RelationKind.CALLS,
            RelationKind.REFERENCES,
            RelationKind.TYPE_USES,
            RelationKind.EXTENDS,
            RelationKind.IMPLEMENTS,
        )
        val USED_KINDS = OPEN_KINDS + RelationKind.OVERRIDES
    }
}
