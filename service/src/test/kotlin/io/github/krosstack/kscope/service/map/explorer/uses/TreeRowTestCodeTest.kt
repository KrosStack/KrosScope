package io.github.krosstack.kscope.service.map.explorer.uses

import io.github.krosstack.kscope.model.NodeRef
import io.github.krosstack.kscope.model.RelationKind
import io.github.krosstack.kscope.model.Symbol
import io.github.krosstack.kscope.model.SymbolFlag
import io.github.krosstack.kscope.service.map.WorkspaceMap
import io.github.krosstack.kscope.service.map.edge
import io.github.krosstack.kscope.service.map.explorer.RelationsWorld
import io.github.krosstack.kscope.service.map.explorer.link.TreeTestCodeFixture
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class TreeRowTestCodeTest {
    @Test
    fun `declared test dependency kinds fold and tag the row in both directions`() {
        val world = RelationsWorld()
        world.links += edge(
            NodeRef.OfModule(world.modules.getValue(":app").id),
            NodeRef.OfModule(world.modules.getValue(":one").id),
            RelationKind.DEPENDS_ON,
        ).copy(attributes = mapOf("configuration" to "testImplementation"))
        val map = world.map()
        val outgoing = checkNotNull(map.explorerUses("m:repo//:app")).uses
        val incoming = checkNotNull(map.explorerUses("m:repo//:one")).usedBy

        listOf(outgoing, incoming).forEach { side ->
            assertTrue(side.groups.isEmpty())
            assertEquals(listOf("tests"), side.tests.single().rows.single().tags.map { it.tag })
        }
    }

    @Test
    fun `outgoing production test and mixed declarations in one main file use the peer end`() {
        listOf(setOf("normal"), setOf("check"), setOf("normal", "check")).forEach { names ->
            val world = RelationsWorld()
            val normal = world.symbol(":app", "normal")
            val check = flaggedNeighbour(world, normal)
            val selected = world.symbol(":one", "selected")
            listOf(normal, check).filter { it.name in names }.forEach { world.link(selected, it) }
            val map = world.map()
            listOf("f:repo//one/main/selected.kt", "m:repo//:one").forEach { selection ->
                val side = checkNotNull(map.explorerUses(selection)).uses
                val isTest = names == setOf("check")
                val rows = if (isTest) side.tests else side.groups
                val other = if (isTest) side.groups else side.tests

                assertEquals(1, (side.groups + side.tests).sumOf { it.rows.size })
                assertTrue(other.isEmpty())
                assertFalse(rows.single().rows.single().tags.any { it.tag == "tests" })
            }
        }
    }

    @Test
    fun `every tree level keeps production and mixed links in production and folds only test links`() {
        val fixture = TreeTestCodeFixture()
        listOf(setOf("normal"), setOf("check"), setOf("normal", "check")).forEach { callers ->
            val map = fixture.map(callers)
            fixture.selections(map).forEach { selection ->
                val side = checkNotNull(map.explorerUses(selection)).usedBy
                val isTest = callers == setOf("check")
                val rows = if (isTest) side.tests else side.groups
                val other = if (isTest) side.groups else side.tests

                assertEquals(1, (side.groups + side.tests).sumOf { it.rows.size }, selection)
                assertTrue(other.isEmpty(), selection)
                assertEquals(isTest, rows.single().rows.single().tags.any { it.tag == "tests" }, selection)
            }
        }
    }

    @Test
    fun `an unrelated flagged test cannot hide a production caller at file or module level`() {
        val world = RelationsWorld()
        val normal = world.symbol(":app", "normal")
        flaggedNeighbour(world, normal)
        world.link(normal, world.symbol(":one", "target"))

        assertProductionRows(world.map())
    }

    @Test
    fun `only the flagged caller makes a mixed main file a test row at file and module level`() {
        val world = RelationsWorld()
        val normal = world.symbol(":app", "normal")
        world.link(flaggedNeighbour(world, normal), world.symbol(":one", "target"))
        val map = world.map()

        listOf("f:repo//one/main/target.kt", "m:repo//:one").forEach { selection ->
            val side = checkNotNull(map.explorerUses(selection)).usedBy
            assertEquals(1, (side.groups + side.tests).sumOf { it.rows.size })
            assertTrue(side.groups.isEmpty(), selection)
            val expected = if (selection.startsWith("m:")) listOf("undeclared", "tests") else listOf("tests")
            assertEquals(expected, side.tests.single().rows.single().tags.map { it.tag }, selection)
        }
    }

    @Test
    fun `mixed callers make production rows without the tests tag at file and module level`() {
        val world = RelationsWorld()
        val normal = world.symbol(":app", "normal")
        val check = flaggedNeighbour(world, normal)
        val target = world.symbol(":one", "target")
        world.link(normal, target)
        world.link(check, target)

        assertProductionRows(world.map())
    }

    @Test
    fun `production calls to test declarations fold by the peer without a tests tag`() {
        val world = RelationsWorld()
        val caller = world.symbol(":app", "normal")
        world.link(caller, world.testSymbol(":one", "check"))
        world.link(caller, world.symbol(":two", "target"))
        val map = world.map()

        listOf("f:repo//app/main/normal.kt", "m:repo//:app").forEach { selection ->
            val side = checkNotNull(map.explorerUses(selection)).uses
            assertEquals(2, (side.groups + side.tests).sumOf { it.rows.size })
            assertEquals(1, side.groups.single().rows.size)
            assertFalse(side.groups.single().rows.single().tags.any { it.tag == "tests" })
            val expected = if (selection.startsWith("m:")) listOf("undeclared") else emptyList()
            assertEquals(expected, side.tests.single().rows.single().tags.map { it.tag })
        }
    }

    @Test
    fun `test calls to production declarations tag the using end without folding the peer`() {
        val world = RelationsWorld()
        world.link(world.testSymbol(":app", "check"), world.symbol(":one", "target"))
        val map = world.map()

        listOf("f:repo//app/checks/check.kt", "m:repo//:app").forEach { selection ->
            val side = checkNotNull(map.explorerUses(selection)).uses

            assertEquals(1, (side.groups + side.tests).sumOf { it.rows.size })
            assertTrue(side.tests.isEmpty(), selection)
            val expected = if (selection.startsWith("m:")) listOf("undeclared", "tests") else listOf("tests")
            assertEquals(expected, side.groups.single().rows.single().tags.map { it.tag }, selection)
        }
    }
    private fun flaggedNeighbour(world: RelationsWorld, normal: Symbol): Symbol {
        val check = world.symbol(":app", "check").copy(declaration = normal.declaration, flags = setOf(SymbolFlag.TEST))
        world.symbols[world.symbols.lastIndex] = check
        return check
    }

    private fun assertProductionRows(map: WorkspaceMap) {
        listOf("f:repo//one/main/target.kt", "m:repo//:one").forEach { selection ->
            val side = checkNotNull(map.explorerUses(selection)).usedBy
            assertEquals(1, (side.groups + side.tests).sumOf { it.rows.size })
            assertTrue(side.tests.isEmpty(), selection)
            assertFalse(side.groups.single().rows.single().tags.any { it.tag == "tests" }, selection)
        }
    }
}
