package io.github.krosstack.kscope.service.map.explorer.uses

import io.github.krosstack.kscope.model.RelationKind
import io.github.krosstack.kscope.model.Scope
import io.github.krosstack.kscope.model.SymbolFlag
import io.github.krosstack.kscope.model.SymbolOrigin
import io.github.krosstack.kscope.service.map.WorkspaceMapBuilder
import io.github.krosstack.kscope.service.map.explorer.link.LinkProvenance
import io.github.krosstack.kscope.service.map.explorer.selection.explorerSelection
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class TreeLibraryUsesTest {
    @Test
    fun `unstored interface and override lift to one library at every supported border`() {
        val map = LibraryUsesFixture().map()
        val group = map.explorer.tree.nodes.values.single { it.kind == "group" && it.label == "nested" }
        listOf("f:repo//app/main/Worker.kt", "m:repo//:app", group.id, "r:repo").forEach { node ->
            val side = checkNotNull(map.explorerUses(node)).uses
            val library = side.groups.single()
            val row = library.rows.single()

            assertEquals(1, (side.groups + side.tests).sumOf { it.rows.size }, node)
            assertEquals("jdk", library.module)
            assertEquals("jdk", row.name)
            assertEquals(listOf("2 uses"), row.counts)
            assertTrue(row.tags.isEmpty())
            assertNull(row.node)
            assertNull(row.symbol)
            assertTrue("uses" in checkNotNull(map.explorerSelection(node)).tabs.map { it.id })
        }
    }

    @Test
    fun `libraries follow project groups and equal weights use stable library names`() {
        val fixture = LibraryUsesFixture()
        val world = fixture.world
        fixture.addComparable()
        world.link(fixture.worker, world.symbol(":one", "Peer", "kotlin.class"), RelationKind.TYPE_USES)
        world.links.reverse()
        val side = checkNotNull(fixture.map().explorerUses("m:repo//:app")).uses

        assertEquals(3, (side.groups + side.tests).sumOf { it.rows.size })
        assertEquals(":one", side.groups.first().rows.single().name)
        assertEquals(listOf("jdk", "org.jetbrains.kotlin:kotlin-stdlib"), side.groups.drop(1).map { it.module })
        assertEquals(
            listOf("jdk", "org.jetbrains.kotlin:kotlin-stdlib"),
            side.groups.drop(1).map { it.rows.single().name },
        )
        assertTrue(side.groups.drop(1).all { it.rows.single().counts == listOf("2 uses") })
    }

    @Test
    fun `declaration selection keeps structural tags and the library type name`() {
        val fixture = LibraryUsesFixture()
        val side = checkNotNull(fixture.map().explorerUses("m:repo//:app", fixture.worker.id.value)).uses
        val row = side.groups.single().rows.single()

        assertEquals("jdk", side.groups.single().module)
        assertEquals("Runnable", row.name)
        assertEquals(listOf("implements", "overrides"), row.tags.map { it.tag })
        assertTrue(row.counts.isEmpty())
        assertNull(row.node)
    }

    @Test
    fun `flagged callers have test provenance without classifying their library peer as test code`() {
        val fixture = LibraryUsesFixture()
        val symbols = fixture.world.symbols
        symbols.indices.forEach { position ->
            symbols[position] = symbols[position].copy(flags = setOf(SymbolFlag.TEST))
        }
        val row = checkNotNull(fixture.map().explorerUses("m:repo//:app")).uses.groups.single().rows.single()

        assertEquals(listOf("2 uses"), row.counts)
        assertEquals(listOf("tests"), row.tags.map { it.tag })
        val provenance = LinkProvenance(fixture.map().explorer)
        assertTrue(fixture.world.links.all { provenance.fromUsingEnd(it).isFromTests })
    }

    @Test
    fun `an unstored id without a library keeps an unnamed outside group`() {
        val fixture = LibraryUsesFixture()
        val peer = fixture.world.symbol(":one", "Removed", "kotlin.interface")
        fixture.world.link(fixture.worker, peer, RelationKind.IMPLEMENTS)
        fixture.world.symbols.remove(peer)
        val side = checkNotNull(fixture.map().explorerUses("m:repo//:app")).uses
        val group = side.groups.single { it.module == null }

        assertEquals(2, (side.groups + side.tests).sumOf { it.rows.size })
        assertEquals("Outside", group.rows.single().name)
        assertEquals(listOf("1 use"), group.rows.single().counts)
        assertTrue(group.rows.single().tags.isEmpty())
        assertNull(group.rows.single().node)
    }

    @Test
    fun `a stored generated target without a file is not a library row`() {
        val fixture = LibraryUsesFixture()
        val peer = fixture.world.symbol(":one", "Generated", "kotlin.interface")
        fixture.world.link(fixture.worker, peer, RelationKind.IMPLEMENTS)
        val facts = fixture.world.facts()
        val generated = peer.copy(
            declaration = null,
            scope = Scope(),
            origin = SymbolOrigin.Generated("sample.codegen", null),
        )
        val symbols = facts.symbols.map { if (it.id == peer.id) generated else it }
        val map = WorkspaceMapBuilder(facts.copy(symbols = symbols)).build()
        val side = checkNotNull(map.explorerUses("m:repo//:app")).uses

        assertEquals(1, (side.groups + side.tests).sumOf { it.rows.size })
        assertEquals("jdk", side.groups.single().module)
    }
}
