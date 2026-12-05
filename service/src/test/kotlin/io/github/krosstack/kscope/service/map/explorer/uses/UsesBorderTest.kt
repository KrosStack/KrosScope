package io.github.krosstack.kscope.service.map.explorer.uses

import io.github.krosstack.kscope.service.map.explorer.selection.explorerSelection
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class UsesBorderTest {
    @Test
    fun `only crossing counted links offer uses at each supported border`() {
        val map = UsesBorderFixture().map()
        val branches = map.explorer.tree.nodes.values
        val internal = branches.single { it.kind == "group" && it.label == "internal" }
        val nested = branches.filter { it.kind == "group" && it.label in setOf("nested", "deep") }
        val imports = "m:repo//:imports"
        val declared = "m:repo//:declared"
        val module = "m:repo//:nested:deep:module"
        val file = "f:repo//nested/deep/module/main/a/b/Nested.kt"

        assertFalse("uses" in assertNotNull(map.explorerSelection(imports)).tabs.map { it.id })
        assertTrue("uses" in assertNotNull(map.explorerSelection(declared)).tabs.map { it.id })
        assertTrue(assertNotNull(map.explorerUses(declared)).uses.groups.single().rows.single().counts.isEmpty())
        assertFalse("uses" in assertNotNull(map.explorerSelection(internal.id)).tabs.map { it.id })
        listOf("m:repo//:internal:one", "m:repo//:internal:two", file).forEach { id ->
            assertTrue("uses" in assertNotNull(map.explorerSelection(id)).tabs.map { it.id }, id)
        }
        assertFalse("uses" in assertNotNull(map.explorerSelection(module)).tabs.map { it.id })
        assertEquals(2, nested.size)
        nested.forEach { branch ->
            assertFalse("uses" in assertNotNull(map.explorerSelection(branch.id)).tabs.map { it.id })
        }
        val directories = branches.filter { it.kind == "directory" }
        assertTrue(directories.isNotEmpty())
        directories.forEach { branch ->
            assertFalse("uses" in assertNotNull(map.explorerSelection(branch.id)).tabs.map { it.id })
            val answer = assertNotNull(map.explorerUses(branch.id))
            assertEquals(listOf("nothing", "nothing"), listOf(answer.usedBy.empty, answer.uses.empty))
        }
    }
}
