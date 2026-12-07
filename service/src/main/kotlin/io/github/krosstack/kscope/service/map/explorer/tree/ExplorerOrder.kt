package io.github.krosstack.kscope.service.map.explorer.tree

internal object ExplorerOrder : Comparator<ExplorerBranch> {
    private const val DIRECTORY_RANK = 3
    private const val FILE_RANK = 4
    private const val OTHER_RANK = 5
    private const val ROOT_FILES_RANK = 8
    private const val LIBRARIES_RANK = 9
    private val ranks = mapOf(
        "repository" to 0,
        "group" to 1,
        "module" to 1,
        "source-set" to 2,
        "directory" to DIRECTORY_RANK,
        "file" to FILE_RANK,
        "root-files" to ROOT_FILES_RANK,
        "libraries" to LIBRARIES_RANK,
    )

    override fun compare(left: ExplorerBranch, right: ExplorerBranch): Int =
        compareValues(ranks[left.kind] ?: OTHER_RANK, ranks[right.kind] ?: OTHER_RANK)
            .takeIf { it != 0 }
            ?: compareValues(left.tag == "tests", right.tag == "tests").takeIf { it != 0 }
            ?: String.CASE_INSENSITIVE_ORDER.compare(left.label, right.label).takeIf { it != 0 }
            ?: left.id.compareTo(right.id)
}
