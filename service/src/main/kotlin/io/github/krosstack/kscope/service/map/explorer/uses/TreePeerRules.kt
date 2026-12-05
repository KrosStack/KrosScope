package io.github.krosstack.kscope.service.map.explorer.uses

import io.github.krosstack.kscope.model.NodeRef
import io.github.krosstack.kscope.model.RelationKind
import io.github.krosstack.kscope.model.Relationship
import io.github.krosstack.kscope.model.Resolution
import io.github.krosstack.kscope.service.map.explorer.declaration.ExplorerDeclarations
import io.github.krosstack.kscope.service.map.explorer.link.ExplorerRelations
import io.github.krosstack.kscope.service.map.explorer.link.SymbolLabels
import io.github.krosstack.kscope.service.map.explorer.tree.ExplorerBranch

internal object TreePeerRules {
    private val repositoryPeers = setOf("repository", "libraries")
    private val modulePeers = setOf("module", "root-files", "libraries")
    private val selectionKinds = setOf("repository", "group", "module", "root-files", "file")

    fun isShown(kind: RelationKind): Boolean = ExplorerRelations.isShown(kind)

    fun canSelect(branch: ExplorerBranch): Boolean = branch.kind in selectionKinds

    fun library(link: Relationship, target: ExplorerBranch?, declarations: ExplorerDeclarations): SymbolLabels? {
        val reference = (link.resolution as? Resolution.Resolved)?.target as? NodeRef.OfSymbol
        return reference?.takeIf { target == null && declarations.byId[it.id.value] == null }
            ?.let { SymbolLabels(it.id) }
    }

    fun levels(other: ExplorerBranch): Map<String, ExplorerBranch?> {
        val ancestors = generateSequence(other) { it.parent }
        return mapOf(
            "repository" to ancestors.firstOrNull { it.kind in repositoryPeers },
            "module" to ancestors.firstOrNull { it.kind in modulePeers },
            "file" to other.takeIf { it.kind == "file" },
        )
    }

    fun peer(selection: ExplorerBranch, levels: Map<String, ExplorerBranch?>): ExplorerBranch? {
        val kind = when (selection.kind) {
            "group", "module", "root-files" -> "module"
            else -> selection.kind
        }
        return levels[kind]?.takeUnless { selection.contains(it) || it.contains(selection) }
    }
}
