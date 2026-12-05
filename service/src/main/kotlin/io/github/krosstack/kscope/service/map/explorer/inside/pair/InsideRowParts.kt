package io.github.krosstack.kscope.service.map.explorer.inside.pair

import io.github.krosstack.kscope.service.map.explorer.inside.InsidePair
import io.github.krosstack.kscope.service.map.explorer.tree.ExplorerBranch

internal class InsideRowParts(pair: InsidePair) {
    private val byFile = pair.from.kind in FILE_CONTAINERS && pair.to.kind in FILE_CONTAINERS

    fun part(box: ExplorerBranch, end: ExplorerBranch): ExplorerBranch = when (box.kind) {
        "module", "root-files" -> if (byFile) within(box, end).firstOrNull { it.kind == "file" } ?: box else box
        "workspace", "repository", "group" -> within(box, end).firstOrNull { it.kind in MODULE_KINDS } ?: end
        else -> end
    }

    private fun within(box: ExplorerBranch, end: ExplorerBranch): Sequence<ExplorerBranch> =
        generateSequence(end) { it.parent }.takeWhile { box.contains(it) }

    private companion object {
        val FILE_CONTAINERS = setOf("module", "root-files", "source-set", "directory")
        val MODULE_KINDS = setOf("module", "root-files")
    }
}
