package io.github.krosstack.kscope.service.map.explorer.tree

import io.github.krosstack.kscope.model.SourceSetRole
import io.github.krosstack.kscope.service.map.WorkspaceMapBuilder
import io.github.krosstack.kscope.service.map.artifactAt
import io.github.krosstack.kscope.service.map.moduleOf
import io.github.krosstack.kscope.service.map.sampleFacts
import io.github.krosstack.kscope.service.map.sampleMap
import io.github.krosstack.kscope.service.map.sourceSetOf
import io.github.krosstack.kscope.service.map.structureOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ExplorerTreeTest {
    @Test
    fun `modules nest under stable groups and an ancestor module keeps its own id`() {
        val modules = listOf(":a", ":feature:x:api", ":feature:x:impl", ":feature", ":")
            .map { moduleOf(it, it.removePrefix(":").replace(':', '/')) }
        val facts = sampleFacts().copy(structure = structureOf(modules, emptyList()), artifacts = emptyList())
        val root = WorkspaceMapBuilder(facts).build().explorerTree().root.also { it.assertUniqueIds() }
        val feature = root.children.first { it.label == "feature" }
        val group = feature.children.single()

        assertEquals("m:repo//:feature", feature.id)
        assertEquals("module", feature.kind)
        assertEquals("g:w:/repo//:feature:x", group.id)
        assertEquals(listOf("api", "impl"), group.children.map { it.label })
        assertEquals(listOf("m:repo//:feature:x:api", "m:repo//:feature:x:impl"), group.children.map { it.id })
        assertFalse(root.children.any { it.id == "m:repo//:" })
        val reversed = facts.copy(structure = facts.structure.copy(modules = modules.reversed()))
        assertEquals(root, WorkspaceMapBuilder(reversed).build().explorerTree().root.also { it.assertUniqueIds() })
    }

    @Test
    fun `source sets use stored roles and sort production before tests`() {
        val module = moduleOf(":app", "app")
        val production = sourceSetOf(module, "testNamedProduction")
        val tests = sourceSetOf(module, "checks").copy(role = SourceSetRole.UNIT_TEST)
        val facts = sampleFacts().copy(
            structure = structureOf(listOf(module), listOf(tests, production)),
            artifacts = listOf(artifactAt("app/checks/A.kt", tests), artifactAt("app/main/B.kt", production)),
        )
        val children = WorkspaceMapBuilder(
            facts,
        ).build().explorerTree().root.also { it.assertUniqueIds() }.children.first().children

        assertEquals(listOf(production.name, tests.name), children.map { it.label })
        assertEquals(listOf(null, "tests"), children.map { it.tag })
    }

    @Test
    fun `existing nodes retain ids and special rows sort last`() {
        val map = sampleMap()
        val root = map.explorerTree().root.also { it.assertUniqueIds() }
        val ids = flatten(root).map { it.id }

        assertEquals(map.overview.nodes.map { it.id }.toSet(), ids.toSet())
        assertEquals(ids.size, ids.toSet().size)
        assertEquals(listOf("module", "module", "root-files", "libraries"), root.children.map { it.kind })
        assertEquals("Files at the root", root.children[2].label)
        assertEquals("Libraries used", root.children.last().label)
        assertTrue(flatten(root).all { it.label.isNotEmpty() })
    }

    private fun flatten(node: ExplorerNode): List<ExplorerNode> = listOf(node) + node.children.flatMap(::flatten)
}
