package io.github.krosstack.kscope.service.map.explorer.tree

import kotlin.test.assertEquals

internal fun ExplorerNode.allNodes(): List<ExplorerNode> = listOf(this) + children.flatMap { it.allNodes() }

internal fun ExplorerNode.assertUniqueIds() {
    val ids = allNodes().map { it.id }
    assertEquals(ids.size, ids.toSet().size, "Every tree node has its own identity")
}
