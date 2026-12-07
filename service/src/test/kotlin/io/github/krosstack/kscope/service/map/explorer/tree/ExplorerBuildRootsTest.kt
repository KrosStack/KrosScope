package io.github.krosstack.kscope.service.map.explorer.tree

import io.github.krosstack.kscope.model.BuildRootId
import io.github.krosstack.kscope.model.ModuleId
import io.github.krosstack.kscope.service.map.WorkspaceMapBuilder
import io.github.krosstack.kscope.service.map.explorer.selection.explorerSelection
import io.github.krosstack.kscope.service.map.moduleOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

class ExplorerBuildRootsTest {
    private val fixture = ExplorerBuildRootsFixture()

    @Test
    fun `a main module and an included build root keep separate identities and children`() {
        val main = moduleOf(":tools", "tools-main")
        val included = moduleOf(":", "tools").copy(
            id = ModuleId("repo//tools:"),
            buildRoot = BuildRootId("repo//tools"),
        )
        val modules = listOf(main, included)
        val facts = fixture.facts(modules)
        val map = WorkspaceMapBuilder(facts).build()
        val tree = map.explorerTree().root.also { it.assertUniqueIds() }

        assertEquals(modules.map { "m:${it.id.value}" }.toSet(), tree.children.map { it.id }.toSet())
        modules.forEach { module ->
            val id = "m:${module.id.value}"
            assertNotNull(map.explorerSelection(id))
            assertEquals(
                listOf("s:${module.id.value}@main"),
                tree.children.single { it.id == id }.children.map { it.id },
            )
        }
        val reversed = facts.copy(structure = facts.structure.copy(modules = modules.reversed()))
        val reversedTree = WorkspaceMapBuilder(reversed).build().explorerTree().root.also { it.assertUniqueIds() }
        assertEquals(tree, reversedTree)
    }

    @Test
    fun `build directories and module paths have separate group namespaces`() {
        val modules = listOf(
            moduleOf(":tools:feature:api", "main/api"),
            moduleOf(":feature:api", "tools/api").copy(
                id = ModuleId("repo//tools:feature:api"),
                buildRoot = BuildRootId("repo//tools"),
            ),
        )
        val tree = WorkspaceMapBuilder(fixture.facts(modules)).build().explorerTree().root

        tree.assertUniqueIds()
        assertEquals(setOf("g:w:/repo//:tools", "g:w:/repo//tools"), tree.children.map { it.id }.toSet())
        assertEquals(
            setOf("g:w:/repo//:tools:feature", "g:w:/repo//tools:feature"),
            tree.children.flatMap { it.children }.map { it.id }.toSet(),
        )
    }

    @Test
    fun `nested build roots remain separate from module hierarchies in either order`() {
        val modules = listOf(
            moduleOf(":tools:checks", "main/checks"),
            moduleOf(":checks", "tools/checks").copy(
                id = ModuleId("repo//tools:checks"),
                buildRoot = BuildRootId("repo//tools"),
            ),
            moduleOf(":", "tools/checks").copy(
                id = ModuleId("repo//tools/checks:"),
                buildRoot = BuildRootId("repo//tools/checks"),
            ),
        )
        val facts = fixture.facts(modules)
        val map = WorkspaceMapBuilder(facts).build()
        val tree = map.explorerTree().root.also { it.assertUniqueIds() }
        val reversed = facts.copy(structure = facts.structure.copy(modules = modules.reversed()))
        val reversedTree = WorkspaceMapBuilder(reversed).build().explorerTree().root.also { it.assertUniqueIds() }

        assertEquals(tree, reversedTree)
        modules.forEach { assertNotNull(map.explorerSelection("m:${it.id.value}")) }
        assertEquals(3, tree.allNodes().count { it.kind == "module" })
    }
}
