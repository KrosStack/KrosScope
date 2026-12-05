package io.github.krosstack.kscope.service.map.explorer.tree

import io.github.krosstack.kscope.service.map.MapNode

internal class ExplorerBranch(
    var id: String,
    var kind: String,
    val label: String,
    val parent: ExplorerBranch?,
    val tag: String? = null,
) {
    val children: MutableList<ExplorerBranch> = mutableListOf()
    var raw: MapNode? = null
    var start: Int = 0
    var end: Int = 0

    init {
        require(kind in explorerKinds) { "Unknown explorer kind: $kind" }
    }

    fun view(): ExplorerNode = ExplorerNode(
        id = id,
        kind = kind,
        label = label,
        icon = kind,
        tag = tag,
        children = children.map { it.view() },
    )

    fun trail(): List<ExplorerBranch> = generateSequence(this) { it.parent }.toList().asReversed()

    fun contains(other: ExplorerBranch): Boolean = other.start >= start && other.start < end

    fun isTest(): Boolean = generateSequence(this) { it.parent }.any { it.tag == "tests" }

    fun module(): ExplorerBranch = generateSequence(this) { it.parent }
        .first { it.kind in MODULE_CONTAINERS }

    fun pathLabel(): String = trail().filter { it.kind in PATH_KINDS }.joinToString(" / ") { it.label }

    private companion object {
        val MODULE_CONTAINERS = setOf("module", "root-files", "repository", "workspace")
        val PATH_KINDS = setOf("module", "group", "root-files", "repository")
    }
}
