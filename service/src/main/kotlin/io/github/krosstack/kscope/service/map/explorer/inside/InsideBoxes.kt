package io.github.krosstack.kscope.service.map.explorer.inside

import io.github.krosstack.kscope.service.map.explorer.tree.ExplorerBranch

internal class InsideBoxes(selection: ExplorerBranch) {
    val holder: ExplorerBranch = effective(selection)
    val boxes: List<ExplorerBranch> = boxesOf(holder)
    val others: List<ExplorerBranch> = if (boxes.isEmpty()) emptyList() else holder.children - boxes.toSet()
    val mode: String = when {
        boxes.any { it.kind == "repository" } -> InsideCodes.REPOSITORY
        boxes.any { it.kind in SPLIT_KINDS } -> InsideCodes.MODULE
        else -> InsideCodes.FILE
    }
    val declarable: Boolean = mode != InsideCodes.FILE

    private fun effective(selection: ExplorerBranch): ExplorerBranch {
        val repositories = selection.children.filter { it.kind == "repository" }
        return if (selection.kind == "workspace" && repositories.size == 1) repositories.single() else selection
    }

    private fun boxesOf(holder: ExplorerBranch): List<ExplorerBranch> {
        val split = holder.children.filter { it.kind in SPLIT_KINDS }
        val sources = holder.children.filter { it.kind == "source-set" }
        return when {
            split.isNotEmpty() -> split
            holder.kind == "module" && sources.isNotEmpty() -> sources
            holder.kind in CONTENT_KINDS -> holder.children
            else -> emptyList()
        }
    }

    private companion object {
        val SPLIT_KINDS = setOf("repository", "group", "module")
        val CONTENT_KINDS = setOf("module", "root-files", "source-set", "directory", "libraries", "library-group")
    }
}
