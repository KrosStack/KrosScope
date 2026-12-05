package io.github.krosstack.kscope.service.map.explorer.uses

import io.github.krosstack.kscope.model.NodeRef
import io.github.krosstack.kscope.model.RelationKind
import io.github.krosstack.kscope.model.Scope
import io.github.krosstack.kscope.service.map.edge
import io.github.krosstack.kscope.service.map.explorer.RelationsWorld
import io.github.krosstack.kscope.service.map.explorer.link.RowLimit
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class TreeUsesTest {
    @Test
    fun `module rows retain declared dependencies without uses and tag undeclared uses`() {
        val world = RelationsWorld()
        val app = world.symbol(":app", "start")
        val one = world.symbol(":one", "first")
        val two = world.symbol(":two", "second")
        world.link(app, one)
        world.link(app, two)
        listOf(":one", ":declaredOnly").forEach { target ->
            world.links += edge(
                NodeRef.OfModule(world.modules.getValue(":app").id),
                NodeRef.OfModule(world.modules.getValue(target).id),
                RelationKind.DEPENDS_ON,
            )
        }
        val side = checkNotNull(world.map().explorerUses("m:repo//:app")).uses
        val rows = side.groups.flatMap { it.rows }.associateBy { it.name }

        assertEquals(3, (side.groups + side.tests).sumOf { it.rows.size })
        assertEquals(listOf("1 use"), rows.getValue(":one").counts)
        assertTrue(rows.getValue(":one").tags.isEmpty())
        assertTrue(rows.getValue(":declaredOnly").counts.isEmpty())
        assertTrue(rows.getValue(":declaredOnly").tags.isEmpty())
        assertEquals(listOf("undeclared"), rows.getValue(":two").tags.map { it.tag })
        assertTrue(side.groups.all { it.module == null && it.repository == null })
    }

    @Test
    fun `test source roles control the fold and dependency provenance controls the tests tag`() {
        val world = RelationsWorld()
        val caller = world.testSymbol(":app", "check")
        val target = world.symbol(":one", "target")
        world.link(caller, target)
        world.links += edge(
            NodeRef.OfModule(world.modules.getValue(":app").id),
            NodeRef.OfModule(world.modules.getValue(":one").id),
            RelationKind.DEPENDS_ON,
        ).copy(scope = Scope(sourceSet = world.tests.getValue(":app").id))
        val map = world.map()
        val outgoing = checkNotNull(map.explorerUses("m:repo//:app")).uses
        val incoming = checkNotNull(map.explorerUses("f:repo//one/main/target.kt")).usedBy

        assertEquals(listOf("tests"), outgoing.groups.single().rows.single().tags.map { it.tag })
        assertEquals(
            listOf("tests"),
            checkNotNull(map.explorerUses("m:repo//:one")).usedBy.tests.single().rows.single().tags.map { it.tag },
        )
        assertEquals(1, (incoming.groups + incoming.tests).sumOf { it.rows.size })
        assertTrue(incoming.groups.isEmpty())
        assertEquals("check.kt", incoming.tests.single().rows.single().name)
    }

    @Test
    fun `files group peers by module and cannot be undeclared`() {
        val world = RelationsWorld()
        val caller = world.symbol(":app", "start")
        world.link(caller, world.symbol(":one", "target"))
        val side = checkNotNull(world.map().explorerUses("f:repo//app/main/start.kt")).uses

        assertEquals(":one", side.groups.single().module)
        assertEquals("target.kt", side.groups.single().rows.single().name)
        assertTrue(side.groups.single().rows.single().tags.isEmpty())
    }

    @Test
    fun `declared library dependencies without uses remain rows without tags`() {
        val world = RelationsWorld()
        world.links += edge(
            NodeRef.OfModule(world.modules.getValue(":app").id),
            NodeRef.OfExternal("maven:example:library"),
            RelationKind.DEPENDS_ON,
        )
        val side = checkNotNull(world.map().explorerUses("m:repo//:app")).uses

        assertEquals(1, (side.groups + side.tests).sumOf { it.rows.size })
        assertEquals("libraries", side.groups.single().rows.single().icon)
        assertTrue(side.groups.single().rows.single().tags.isEmpty())
    }

    @Test
    fun `a lifted peer containing the selected file is skipped`() {
        val world = RelationsWorld()
        val caller = world.symbol(":app", "start")
        world.links += edge(NodeRef.OfSymbol(caller.id), NodeRef.OfModule(world.modules.getValue(":app").id))
        val uses = checkNotNull(world.map().explorerUses("f:repo//app/main/start.kt"))

        assertEquals(0, (uses.uses.groups + uses.uses.tests).sumOf { it.rows.size })
        assertEquals(0, (uses.usedBy.groups + uses.usedBy.tests).sumOf { it.rows.size })
    }

    @Test
    fun `tree answers retain all rows in weight and ordinal name order`() {
        val world = RelationsWorld()
        val caller = world.symbol(":app", "start")
        listOf("zeta", "beta", "Alpha", "delta", "echo", "foxtrot", "golf", "hotel").forEach {
            world.link(caller, world.symbol(":one", it))
        }
        val side = checkNotNull(world.map().explorerUses("f:repo//app/main/start.kt", limit = RowLimit.ALL)).uses

        assertEquals(8, (side.groups + side.tests).sumOf { it.rows.size })
        assertEquals("Alpha.kt", side.groups.single().rows.first().name)
        assertEquals(8, side.groups.single().rows.size)
        assertFalse(side.groups.single().rows.any { it.tags.isNotEmpty() })
    }

    @Test
    fun `unknown nodes and mismatched symbols are absent`() {
        val world = RelationsWorld()
        val symbol = world.symbol(":one", "target")
        val map = world.map()

        assertNull(map.explorerUses("unknown"))
        assertNull(map.explorerUses("m:repo//:app", symbol.id.value))
        assertNull(map.explorerUses("m:repo//:one", "unknown"))
    }

    @Test
    fun `import and co change links cannot create rows`() {
        val world = RelationsWorld()
        val caller = world.symbol(":app", "start")
        val target = world.symbol(":one", "target")
        world.link(caller, target, RelationKind.IMPORTS)
        world.link(caller, target, RelationKind.CO_CHANGES_WITH)

        assertEquals("Uses", checkNotNull(world.map().explorerUses("m:repo//:app")).uses.heading)
    }
}
