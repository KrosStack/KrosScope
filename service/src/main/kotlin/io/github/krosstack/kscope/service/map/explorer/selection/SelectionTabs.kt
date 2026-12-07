package io.github.krosstack.kscope.service.map.explorer.selection

import io.github.krosstack.kscope.service.map.explorer.ExplorerIndex
import io.github.krosstack.kscope.service.map.explorer.declaration.ExplorerDeclaration
import io.github.krosstack.kscope.service.map.explorer.declaration.flowTabs
import io.github.krosstack.kscope.service.map.explorer.hierarchy.hierarchyOf
import io.github.krosstack.kscope.service.map.explorer.inside.InsideBoxes
import io.github.krosstack.kscope.service.map.explorer.tree.ExplorerBranch
import io.github.krosstack.kscope.service.map.explorer.uses.UsesSelection

/**
 * Keeps affects last for modules, files and declarations by kind. Checking whether that answer has content would
 * walk the index, so its tab stays available even when the answer is an empty finding.
 */
internal class SelectionTabs(private val index: ExplorerIndex) {
    private val uses = UsesSelection(index)

    fun node(branch: ExplorerBranch): List<String> = buildList {
        if (InsideBoxes(branch).boxes.isNotEmpty()) add("inside")
        if (uses.hasRows(branch)) add("uses")
        if (branch.kind == "module" || branch.kind == "file") add("affects")
    }

    fun declaration(declaration: ExplorerDeclaration): List<String> = buildList {
        addAll(flowTabs(declaration.symbol))
        if (uses.hasRows(declaration)) add("uses")
        if (index.hierarchyOf(declaration)?.hasContent == true) add("hierarchy")
        add("affects")
    }
}
