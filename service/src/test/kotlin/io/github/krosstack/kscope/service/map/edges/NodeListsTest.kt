package io.github.krosstack.kscope.service.map.edges

import io.github.krosstack.kscope.service.map.tree.NONE
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals

class NodeListsTest {
    @Test
    fun `node slices include every assigned item in input order`() {
        val lists = NodeLists.group(3, intArrayOf(2, 0, NONE, 2, 0, 2))

        assertContentEquals(intArrayOf(1, 4), lists.items(0))
        assertContentEquals(intArrayOf(), lists.items(1))
        assertContentEquals(intArrayOf(0, 3, 5), lists.items(2))
        assertEquals(2, lists.size(0))
        assertEquals(0, lists.size(1))
        assertEquals(3, lists.size(2))
    }

    @Test
    fun `nodes without assigned items have empty slices`() {
        val lists = NodeLists.group(2, intArrayOf(NONE, NONE))

        assertContentEquals(intArrayOf(), lists.items(0))
        assertContentEquals(intArrayOf(), lists.items(1))
    }
}
