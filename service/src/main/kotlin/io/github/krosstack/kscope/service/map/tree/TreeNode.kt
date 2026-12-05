package io.github.krosstack.kscope.service.map.tree

internal const val NONE = -1

internal class TreeNode(
    val id: String,
    val type: String,
    val label: String,
    val parent: TreeNode?,
    val facts: NodeFacts = NodeFacts(),
) {
    val children = mutableListOf<TreeNode>()
    var position = NONE
}

internal fun TreeNode.child(id: String, type: String, label: String, facts: NodeFacts = NodeFacts()): TreeNode =
    TreeNode(id, type, label, this, facts).also { children.add(it) }
