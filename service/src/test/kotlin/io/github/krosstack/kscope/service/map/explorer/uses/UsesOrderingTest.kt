package io.github.krosstack.kscope.service.map.explorer.uses

import io.github.krosstack.kscope.model.NodeRef
import io.github.krosstack.kscope.model.RelationKind
import io.github.krosstack.kscope.service.map.WorkspaceMapBuilder
import io.github.krosstack.kscope.service.map.edge
import io.github.krosstack.kscope.service.map.explorer.RelationsWorld
import io.github.krosstack.kscope.service.map.moduleOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class UsesOrderingTest {
    @Test
    fun `group weights precede group names and row weights precede row names`() {
        val world = RelationsWorld()
        val selected = world.symbol(":app", "target")
        val heavy = world.symbol(":two", "Zulu")
        val light = world.symbol(":two", "Alpha")
        world.link(world.symbol(":one", "first"), selected)
        repeat(3) { world.link(heavy, selected) }
        world.link(light, selected)
        val side = checkNotNull(world.map().explorerUses("m:repo//:app", selected.id.value)).usedBy

        assertEquals(listOf(":two", ":one"), side.groups.map { it.module })
        assertEquals(listOf("Zulu", "Alpha"), side.groups.first().rows.map { it.name })
        assertEquals(listOf("3 uses"), side.groups.first().rows.first().counts)
    }

    @Test
    fun `parent module peers are skipped rather than pointing back above the selection`() {
        val world = RelationsWorld()
        val parent = world.modules.getValue(":app")
        val child = moduleOf(":app:child", "app/child")
        val facts = world.facts().copy(
            structure = world.facts().structure.copy(modules = listOf(parent, child), sourceSets = emptyList()),
            relationships = listOf(edge(NodeRef.OfModule(child.id), NodeRef.OfModule(parent.id))),
        )
        val answer = checkNotNull(WorkspaceMapBuilder(facts).build().explorerUses("m:repo//:app:child"))

        assertEquals(0, (answer.uses.groups + answer.uses.tests).sumOf { it.rows.size })
        assertEquals(0, (answer.usedBy.groups + answer.usedBy.tests).sumOf { it.rows.size })
    }

    @Test
    fun `incoming test links alone go behind the tests fold`() {
        val world = RelationsWorld()
        val target = world.symbol(":app", "target")
        val peer = world.testSymbol(":one", "testContract")
        world.link(peer, target, RelationKind.TESTS)
        val side = checkNotNull(world.map().explorerUses("m:repo//:app")).usedBy

        assertEquals(1, (side.groups + side.tests).sumOf { it.rows.size })
        assertTrue(side.groups.isEmpty())
        assertEquals(":one", side.tests.single().rows.single().name)
        assertEquals(listOf("tests"), side.tests.single().rows.single().tags.map { it.tag })
    }

    @Test
    fun `equal weights order rows by name ordinal ignoring case`() {
        val world = RelationsWorld()
        val selected = world.symbol(":app", "target")
        listOf("beta", "Charlie", "Alpha", "alpha2").forEach { world.link(world.symbol(":one", it), selected) }
        val side = checkNotNull(world.map().explorerUses("m:repo//:app", selected.id.value)).usedBy

        assertEquals(listOf("Alpha", "alpha2", "beta", "Charlie"), side.groups.single().rows.map { it.name })
    }
}
