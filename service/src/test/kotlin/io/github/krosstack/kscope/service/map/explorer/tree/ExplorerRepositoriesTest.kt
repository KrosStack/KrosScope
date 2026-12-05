package io.github.krosstack.kscope.service.map.explorer.tree

import io.github.krosstack.kscope.model.BuildRootId
import io.github.krosstack.kscope.model.ModuleId
import io.github.krosstack.kscope.model.Repository
import io.github.krosstack.kscope.model.RepositoryId
import io.github.krosstack.kscope.service.map.MapNode
import io.github.krosstack.kscope.service.map.WorkspaceMap
import io.github.krosstack.kscope.service.map.WorkspaceMapBuilder
import io.github.krosstack.kscope.service.map.artifactAt
import io.github.krosstack.kscope.service.map.explorer.selection.explorerSelection
import io.github.krosstack.kscope.service.map.moduleOf
import io.github.krosstack.kscope.service.map.sampleFacts
import io.github.krosstack.kscope.service.map.sourceSetOf
import io.github.krosstack.kscope.service.map.structureOf
import io.github.krosstack.kscope.service.map.tree.MapFacts
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ExplorerRepositoriesTest {
    @Test
    fun `libraries are the last workspace child even when the old tree nests them in a repository`() {
        val original = WorkspaceMapBuilder(repositoryFacts()).build()
        val nodes = original.overview.nodes + listOf(
            MapNode("L:", 1, "libraries", "Libraries"),
            MapNode("g:example", original.overview.nodes.size, "library-group", "example"),
        )
        val map = WorkspaceMap(original.overview.copy(nodes = nodes), original.explorer.data)
        val root = map.explorerTree().root.also { it.assertUniqueIds() }

        root.assertUniqueIds()
        assertEquals(listOf("repository", "repository", "libraries"), root.children.map { it.kind })
        assertEquals("Libraries used", root.children.last().label)
        assertEquals("g:example", root.children.last().children.single().id)
        assertEquals(listOf("w:", "L:"), checkNotNull(map.explorerSelection("L:")).trail.map { it.node })
    }

    @Test
    fun `a root project places sources and files directly under the workspace`() {
        val module = moduleOf(":", "")
        val sourceSet = sourceSetOf(module, "main")
        val facts = sampleFacts().copy(
            structure = structureOf(listOf(module), listOf(sourceSet)),
            artifacts = listOf(artifactAt("src/Root.kt", sourceSet), artifactAt("settings.gradle.kts")),
            symbols = emptyList(),
            relationships = emptyList(),
        )
        val root = WorkspaceMapBuilder(facts).build().explorerTree().root.also { it.assertUniqueIds() }

        assertEquals(listOf("source-set", "root-files"), root.children.map { it.kind })
        assertEquals("s:repo//:@main", root.children.first().id)
        assertEquals("f:repo//src/Root.kt", root.children.first().children.single().id)
        assertFalse(root.children.any { it.kind == "module" })
    }

    @Test
    fun `repositories have separate stable group identities even for identical module paths`() {
        val map = WorkspaceMapBuilder(repositoryFacts()).build()
        val root = map.explorerTree().root.also { it.assertUniqueIds() }

        assertEquals(listOf("r:one", "r:two"), root.children.map { it.id })
        assertEquals(
            listOf("g:r:one/one//:feature", "g:r:two/two//:feature"),
            root.children.map { it.children.single().id },
        )
        assertEquals(
            listOf("m:one//:feature:x", "m:two//:feature:x"),
            root.children.map { it.children.single().children.single().id },
        )
        assertTrue(root.children.all { it.kind == "repository" })
    }

    @Test
    fun `one comparator ranks all rows then uses ordinal ignoring case label and id`() {
        val kinds = listOf(
            "libraries",
            "root-files",
            "library",
            "file",
            "directory",
            "source-set",
            "module",
            "group",
            "repository",
        )
        val branches = kinds.map { ExplorerBranch(it, it, "same", null) }.sortedWith(ExplorerOrder)
        val labels = listOf("beta", "Alpha", "alpha").map { ExplorerBranch(it, "module", it, null) }

        val expected = listOf(
            "repository",
            "group",
            "module",
            "source-set",
            "directory",
            "file",
            "library",
            "root-files",
            "libraries",
        )
        assertEquals(expected, branches.map { it.kind })
        assertEquals(listOf("Alpha", "alpha", "beta"), labels.sortedWith(ExplorerOrder).map { it.label })
        assertEquals(ExplorerOrder.compare(labels[1], labels[2]), "Alpha".compareTo("alpha"))
    }

    private fun repositoryFacts(): MapFacts {
        val facts = sampleFacts()
        val repositories = listOf("one", "two").map { Repository(RepositoryId(it), it, null, null) }
        val roots = repositories.map {
            facts.structure.buildRoots.first().copy(id = BuildRootId("${it.id.value}//"), repository = it.id)
        }
        val modules = roots.map {
            moduleOf(":feature:x", "feature/x").copy(
                id = ModuleId("${it.repository.value}//:feature:x"),
                buildRoot = it.id,
            )
        }
        val structure = facts.structure.copy(
            repositories = repositories,
            buildRoots = roots,
            modules = modules,
            sourceSets = emptyList(),
        )
        return facts.copy(
            structure = structure,
            artifacts = emptyList(),
            symbols = emptyList(),
            relationships = emptyList(),
        )
    }
}
