package io.github.krosstack.kscope.service.map.explorer.inside

import io.github.krosstack.kscope.model.Repository
import io.github.krosstack.kscope.model.RepositoryId
import io.github.krosstack.kscope.service.map.MapNode
import io.github.krosstack.kscope.service.map.WorkspaceMap
import io.github.krosstack.kscope.service.map.WorkspaceMapBuilder
import io.github.krosstack.kscope.service.map.artifactAt
import io.github.krosstack.kscope.service.map.explorer.RelationsWorld
import io.github.krosstack.kscope.service.map.explorer.selection.explorerSelection
import io.github.krosstack.kscope.service.map.explorer.tree.explorerTree
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

class InsideHolderTest {
    @Test
    fun `a flattened root project without split children has no picture or inside tab`() {
        val world = RelationsWorld(listOf(":"))
        val facts = world.facts().copy(artifacts = listOf(artifactAt("main/Root.kt", world.main.getValue(":"))))
        val map = WorkspaceMapBuilder(facts).build()
        val answer = assertNotNull(map.explorerInside("w:"))

        assertEquals(ExplorerInside("w:", "file", declarable = false), answer)
        assertEquals(emptyList(), assertNotNull(map.explorerSelection("w:")).tabs.map { it.id })
        assertEquals(listOf("Root.kt"), assertNotNull(map.explorerInside("s:repo//:@main")).loose.map { it.label })
    }

    @Test
    fun `a workspace with one repository node promotes that repository even beside libraries`() {
        val world = RelationsWorld()
        world.link(world.symbol(":app", "A"), world.symbol(":one", "B"))
        val original = repositoryMap(world)
        val retained = original.overview.nodes.dropLast(1)
        assertEquals("r:spare", original.overview.nodes.last().id)
        val nodes = retained + MapNode("L:", 0, "libraries", "Libraries")
        val map = WorkspaceMap(original.overview.copy(nodes = nodes), original.explorer.data)
        val answer = assertNotNull(map.explorerInside("w:"))

        assertEquals(listOf("repository", "libraries"), map.explorerTree().root.children.map { it.kind })
        assertEquals("r:repo", answer.node)
        assertEquals("module", answer.mode)
        assertEquals(listOf("app", "one"), answer.boxes.map { it.label })
        assertEquals(answer, map.explorerInside("r:repo"))
    }

    @Test
    fun `a repository shows groups and modules with root files apart`() {
        val world = RelationsWorld(listOf(":app", ":core:data"))
        val facts = world.facts()
        val structure = facts.structure.copy(
            repositories = facts.structure.repositories + Repository(RepositoryId("spare"), "zzz", null, null),
        )
        val map = WorkspaceMapBuilder(facts.copy(structure = structure, artifacts = listOf(artifactAt("Root.kt"))))
            .build()
        val answer = assertNotNull(map.explorerInside("r:repo"))

        assertEquals("module", answer.mode)
        assertEquals(listOf("app", "core"), answer.loose.map { it.label })
        assertEquals(listOf("0 files", "1 module"), answer.loose.map { it.fact })
        assertEquals(
            listOf(InsideNode("m:repo//(root files)", "root-files", "Files at the root", icon = "root-files")),
            answer.others,
        )
        val rootFiles = assertNotNull(map.explorerInside(answer.others.single().node))
        assertEquals(listOf("Root.kt"), rootFiles.loose.map { it.label })
        assertEquals(listOf("10 lines"), rootFiles.loose.map { it.fact })
    }

    @Test
    fun `several repository boxes use repository mode and their quiet facts count modules or files`() {
        val world = RelationsWorld()
        val answer = assertNotNull(repositoryMap(world).explorerInside("w:"))

        assertEquals("w:", answer.node)
        assertEquals("repository", answer.mode)
        assertEquals(true, answer.declarable)
        assertEquals(listOf("repo", "zzz"), answer.loose.map { it.label })
        assertEquals(listOf("4 modules", "0 files"), answer.loose.map { it.fact })
        assertEquals(emptyList(), answer.others)
    }

    private fun repositoryMap(world: RelationsWorld): WorkspaceMap {
        val facts = world.facts()
        val structure = facts.structure.copy(
            repositories = facts.structure.repositories + Repository(RepositoryId("spare"), "zzz", null, null),
        )
        return WorkspaceMapBuilder(facts.copy(structure = structure)).build()
    }
}
