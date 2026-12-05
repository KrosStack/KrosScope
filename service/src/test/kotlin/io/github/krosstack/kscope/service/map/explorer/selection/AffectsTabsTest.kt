package io.github.krosstack.kscope.service.map.explorer.selection

import io.github.krosstack.kscope.service.map.explorer.ExplorerFixture
import io.github.krosstack.kscope.service.map.explorer.link.TreeTestCodeFixture
import io.github.krosstack.kscope.service.map.explorer.tree.ExplorerNode
import io.github.krosstack.kscope.service.map.explorer.tree.explorerTree
import io.github.krosstack.kscope.service.map.sampleMap
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

class AffectsTabsTest {
    @Test
    fun `affects is the last tab of modules files and declarations even without affected content`() {
        val fixture = ExplorerFixture()
        val declaration = fixture.symbol("change")
        val map = fixture.map(declaration)

        listOf("m:repo//:app" to null, fixture.fileId to null, fixture.fileId to declaration.id.value)
            .forEach { (node, symbol) ->
                val tabs = assertNotNull(map.explorerSelection(node, symbol)).tabs.map { it.id }
                assertEquals("affects", tabs.last())
                assertEquals(1, tabs.count { it == "affects" })
            }
    }

    @Test
    fun `affects is absent from every other selection kind`() {
        val maps = listOf(sampleMap(), TreeTestCodeFixture().map(emptySet()))
        val kinds = maps.flatMap { map ->
            flatten(map.explorerTree().root).map { node ->
                val tabs = assertNotNull(map.explorerSelection(node.id)).tabs.map { it.id }
                assertEquals(node.kind in setOf("module", "file"), "affects" in tabs, node.kind)
                node.kind
            }
        }
        val absent = setOf("workspace", "repository", "group", "directory", "library", "source-set", "root-files")
        assertEquals(absent, kinds.filter { it in absent }.toSet())
    }

    private fun flatten(node: ExplorerNode): List<ExplorerNode> = listOf(node) + node.children.flatMap(::flatten)
}
