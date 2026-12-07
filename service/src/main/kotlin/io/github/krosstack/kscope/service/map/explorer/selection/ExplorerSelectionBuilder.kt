package io.github.krosstack.kscope.service.map.explorer.selection

import io.github.krosstack.kscope.service.map.explorer.ExplorerIndex
import io.github.krosstack.kscope.service.map.explorer.declaration.ExplorerDeclaration
import io.github.krosstack.kscope.service.map.explorer.tree.ExplorerBranch

internal class ExplorerSelectionBuilder(private val index: ExplorerIndex) {
    fun build(node: String, symbol: String?): ExplorerSelection? {
        val branch = index.tree.nodes[node] ?: return null
        val declaration = symbol?.let { index.declarations.byId[it] }
        val isValid = symbol == null || declaration?.branch?.let(branch::contains) == true
        return if (isValid) selection(branch, declaration) else null
    }

    private fun selection(branch: ExplorerBranch, declaration: ExplorerDeclaration?): ExplorerSelection {
        val subject = declaration?.let(index.subjects::declaration) ?: index.subjects.node(branch)
        val tabs = declaration?.let(index.tabs::declaration) ?: index.tabs.node(branch)
        return ExplorerSelection(
            node = branch.id,
            kind = branch.kind,
            trail = trail(branch, declaration),
            owner = owner(declaration),
            subject = subject,
            tabs = tabs.map(tabTitles::getValue),
            finding = "The index describes nothing inside ${subject.title} or around it.".takeIf { tabs.isEmpty() },
            members = if (branch.kind == "file") {
                SelectionMembers(index.declarations.byNode[branch.id].orEmpty()).build()
            } else {
                null
            },
        )
    }

    private fun owner(declaration: ExplorerDeclaration?): SelectionOwner? {
        val id = declaration?.owner
        val label = declaration?.name?.owner
        val branch = index.declarations.byId[id?.value]?.branch
        return if (id != null && label != null && branch != null) {
            SelectionOwner(node = branch.id, symbol = id.value, label = label)
        } else {
            null
        }
    }

    private fun trail(branch: ExplorerBranch, declaration: ExplorerDeclaration?): List<SelectionTrail> {
        val visited = mutableSetOf<String>()
        val owners = generateSequence(declaration) { index.declarations.byId[it.owner?.value] }
            .takeWhile { visited.add(it.symbol.id.value) }.mapNotNull(::owner).toList().asReversed()
        val selected = declaration?.let { item ->
            val destination = checkNotNull(item.branch)
            SelectionTrail(destination.id, index.subjects.declaration(item).title, item.symbol.id.value)
        }
        return branch.trail().map { SelectionTrail(it.id, it.label) } +
            owners.map { SelectionTrail(node = it.node, label = it.label, symbol = it.symbol) } +
            listOfNotNull(selected)
    }
}
