package io.github.krosstack.kscope.service.map.explorer.uses

import io.github.krosstack.kscope.model.NodeRef
import io.github.krosstack.kscope.model.RelationKind
import io.github.krosstack.kscope.model.Repository
import io.github.krosstack.kscope.model.RepositoryId
import io.github.krosstack.kscope.service.map.WorkspaceMap
import io.github.krosstack.kscope.service.map.WorkspaceMapBuilder
import io.github.krosstack.kscope.service.map.edge
import io.github.krosstack.kscope.service.map.edges.EdgeTable
import io.github.krosstack.kscope.service.map.explorer.RelationsWorld
import io.github.krosstack.kscope.service.map.explorer.selection.explorerSelection
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class TreeUsesIndexTest {
    @Test
    fun `tree availability reads every edge once per snapshot and never again on selection`() {
        val world = LibraryUsesFixture().world
        val caller = world.symbol(":app", "start")
        world.link(caller, world.symbol(":one", "target"))
        world.link(caller, world.symbol(":two", "other"))
        val original = world.map()
        val data = original.explorer.data
        val edges = data.edges
        val counted = CountingRelationships(edges.relationships)
        val snapshot = WorkspaceMap(
            original.overview,
            data.copy(edges = EdgeTable(counted, edges.fromNodes, edges.toNodes)),
        )
        val selection = UsesSelection(snapshot.explorer)
        val branch = snapshot.explorer.tree.nodes.getValue("m:repo//:app")

        snapshot.explorer.tree.nodes.values.filter { it.kind in setOf("workspace", "source-set") }.forEach {
            assertFalse(selection.hasRows(it))
        }
        assertEquals(0, counted.reads)
        assertTrue(selection.hasRows(branch))
        assertEquals(counted.size, counted.reads)
        snapshot.explorer.tree.nodes.values.forEach { node ->
            selection.hasRows(node)
            assertNotNull(snapshot.explorerSelection(node.id))
        }
        assertEquals(counted.size, counted.reads)
    }

    @Test
    fun `availability belongs to its snapshot`() {
        val world = RelationsWorld()
        val caller = world.symbol(":app", "start")
        val target = world.symbol(":one", "target")
        val before = world.map()
        world.link(caller, target)
        val after = world.map()

        assertFalse("uses" in assertNotNull(before.explorerSelection("m:repo//:app")).tabs.map { it.id })
        assertTrue("uses" in assertNotNull(after.explorerSelection("m:repo//:app")).tabs.map { it.id })
        assertFalse("uses" in assertNotNull(before.explorerSelection("m:repo//:app")).tabs.map { it.id })
    }

    @Test
    fun `availability agrees with tree answers for every relation kind`() {
        RelationKind.entries.forEach { kind ->
            val world = RelationsWorld()
            world.link(world.symbol(":app", "start"), world.symbol(":one", "target"), kind)
            val snapshot = world.map()
            snapshot.explorer.tree.nodes.values.forEach { branch ->
                val answer = assertNotNull(snapshot.explorerUses(branch.id))
                val offered = "uses" in assertNotNull(snapshot.explorerSelection(branch.id)).tabs.map { it.id }
                assertEquals(answer.usedBy.empty == null || answer.uses.empty == null, offered, "$kind ${branch.id}")
            }
        }
        val libraryMap = LibraryUsesFixture().map()
        libraryMap.explorer.tree.nodes.values.forEach { branch ->
            val answer = assertNotNull(libraryMap.explorerUses(branch.id))
            val offered = "uses" in assertNotNull(libraryMap.explorerSelection(branch.id)).tabs.map { it.id }
            assertEquals(answer.usedBy.empty == null || answer.uses.empty == null, offered, branch.id)
        }
    }

    @Test
    fun `crossing links to containers do not mark files without a file peer`() {
        val world = RelationsWorld()
        val caller = world.symbol(":app", "start")
        world.links += edge(NodeRef.OfSymbol(caller.id), NodeRef.OfModule(world.modules.getValue(":app").id))
        world.links += edge(NodeRef.OfSymbol(caller.id), NodeRef.OfModule(world.modules.getValue(":one").id))
        val snapshot = world.map()
        val file = "f:repo//app/main/start.kt"
        val answer = assertNotNull(snapshot.explorerUses(file))

        assertEquals(listOf("nothing", "nothing"), listOf(answer.usedBy.empty, answer.uses.empty))
        assertFalse("uses" in assertNotNull(snapshot.explorerSelection(file)).tabs.map { it.id })
        assertTrue("uses" in assertNotNull(snapshot.explorerSelection("m:repo//:app")).tabs.map { it.id })
        assertTrue("uses" in assertNotNull(snapshot.explorerSelection("m:repo//:one")).tabs.map { it.id })
    }

    @Test
    fun `library links mark repositories and modules but cannot supply a file peer`() {
        val world = RelationsWorld()
        val caller = world.symbol(":app", "start")
        world.links += edge(NodeRef.OfSymbol(caller.id), NodeRef.OfExternal("maven:sample:library"))
        val facts = world.facts()
        val structure = facts.structure.copy(
            repositories = facts.structure.repositories + Repository(RepositoryId("other"), "Other", null, null),
        )
        val snapshot = WorkspaceMapBuilder(facts.copy(structure = structure)).build()

        listOf("r:repo", "m:repo//:app", "f:repo//app/main/start.kt").forEach { node ->
            val answer = assertNotNull(snapshot.explorerUses(node))
            val offered = "uses" in assertNotNull(snapshot.explorerSelection(node)).tabs.map { it.id }
            assertEquals(answer.usedBy.empty == null || answer.uses.empty == null, offered, node)
        }
        assertTrue("uses" in assertNotNull(snapshot.explorerSelection("r:repo")).tabs.map { it.id })
        assertTrue("uses" in assertNotNull(snapshot.explorerSelection("m:repo//:app")).tabs.map { it.id })
        assertFalse("uses" in assertNotNull(snapshot.explorerSelection("f:repo//app/main/start.kt")).tabs.map { it.id })
    }
}
