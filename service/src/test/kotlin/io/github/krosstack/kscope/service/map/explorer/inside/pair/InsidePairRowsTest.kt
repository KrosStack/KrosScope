package io.github.krosstack.kscope.service.map.explorer.inside.pair

import io.github.krosstack.kscope.model.SymbolFlag
import io.github.krosstack.kscope.service.map.explorer.RelationsWorld
import io.github.krosstack.kscope.service.map.explorer.inside.InsideLimit
import io.github.krosstack.kscope.service.map.explorer.inside.InsideNode
import io.github.krosstack.kscope.service.map.explorer.uses.UsesBorderFixture
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class InsidePairRowsTest {
    @Test
    fun `a module beside a folder stays a module while the folder lists its inner modules`() {
        val world = RelationsWorld(listOf(":app", ":feature:one"))
        val app = world.symbol(":app", "Caller")
        val feature = world.symbol(":feature:one", "Target")
        world.link(app, feature)
        world.link(feature, app)
        val map = world.map()
        val forward = assertNotNull(map.explorerInsidePair("w:", "m:repo//:app", "g:w:/repo//:feature"))
        val reverse = assertNotNull(map.explorerInsidePair("w:", "g:w:/repo//:feature", "m:repo//:app"))

        assertEquals(InsideNode("m:repo//:app", "module", ":app", icon = "module"), forward.rows.single().from)
        assertEquals(
            InsideNode("m:repo//:feature:one", "module", ":feature:one", icon = "module"),
            forward.rows.single().to,
        )
        assertEquals(listOf("undeclared"), forward.rows.single().tags.map { it.tag })
        assertEquals(forward.rows.single().from, reverse.rows.single().to)
        assertEquals(forward.rows.single().to, reverse.rows.single().from)
    }

    @Test
    fun `a row is a test row by its links even in a production source set`() {
        val world = RelationsWorld()
        val test = world.symbol(":app", "Check").copy(flags = setOf(SymbolFlag.TEST))
        world.symbols[0] = test
        val from = world.symbol(":app", "Production")
        val target = world.symbol(":one", "Target")
        world.link(test, target)
        world.link(from, target)
        val answer = assertNotNull(world.map().explorerInsidePair("w:", "m:repo//:app", "m:repo//:one"))

        assertEquals(listOf("2 uses"), answer.counts)
        assertEquals(listOf("undeclared"), answer.tags.map { it.tag })
        assertEquals(listOf("Check.kt", "Production.kt"), answer.rows.map { it.from.label })
        assertEquals(listOf(listOf("tests"), emptyList()), answer.rows.map { row -> row.tags.map { it.tag } })
    }

    @Test
    fun `two folders list their modules by full path`() {
        val world = RelationsWorld(listOf(":feature:one", ":core:two"))
        world.link(world.symbol(":feature:one", "A"), world.symbol(":core:two", "B"))
        val answer = assertNotNull(
            world.map().explorerInsidePair("w:", "g:w:/repo//:feature", "g:w:/repo//:core"),
        )

        assertEquals(listOf("1 use"), answer.counts)
        assertEquals(listOf("undeclared"), answer.tags.map { it.tag })
        val row = answer.rows.single()
        assertEquals(InsideNode("m:repo//:feature:one", "module", ":feature:one", icon = "module"), row.from)
        assertEquals(InsideNode("m:repo//:core:two", "module", ":core:two", icon = "module"), row.to)
        assertEquals(listOf("1 use"), row.counts)
        assertEquals(listOf("undeclared"), row.tags.map { it.tag })
    }

    @Test
    fun `two modules list files and do not mark file rows undeclared`() {
        val world = RelationsWorld()
        world.link(world.symbol(":app", "Caller"), world.symbol(":one", "Target"))
        val answer = assertNotNull(world.map().explorerInsidePair("w:", "m:repo//:app", "m:repo//:one"))
        val row = answer.rows.single()

        assertEquals(InsideNode("f:repo//app/main/Caller.kt", "file", "Caller.kt", icon = "file"), row.from)
        assertEquals(InsideNode("f:repo//one/main/Target.kt", "file", "Target.kt", icon = "file"), row.to)
        assertEquals(listOf("1 use"), row.counts)
        assertEquals(emptyList(), row.tags)
        assertEquals(null, answer.more)
    }

    @Test
    fun `rows sort by uses then names and show six until all is requested`() {
        val world = RelationsWorld()
        val to = world.symbol(":one", "Target")
        for (position in 7 downTo 0) {
            val from = world.symbol(":app", "Caller$position")
            repeat(if (position == 7) 2 else 1) { world.link(from, to) }
        }
        val map = world.map()
        val first = assertNotNull(map.explorerInsidePair("w:", "m:repo//:app", "m:repo//:one"))
        val all = assertNotNull(map.explorerInsidePair("w:", "m:repo//:app", "m:repo//:one", InsideLimit.ALL))

        assertEquals(
            listOf("Caller7.kt", "Caller0.kt", "Caller1.kt", "Caller2.kt", "Caller3.kt", "Caller4.kt"),
            first.rows.map { it.from.label },
        )
        assertEquals(listOf("9 uses"), first.counts)
        assertEquals("+2 more", first.more)
        assertEquals(first.rows, all.rows.take(6))
        assertEquals(listOf("Caller5.kt", "Caller6.kt"), all.rows.drop(6).map { it.from.label })
        assertEquals(null, all.more)
    }

    @Test
    fun `unknown holders non boxes and pairs without counted links are absent`() {
        val map = UsesBorderFixture().map()

        assertNull(map.explorerInsidePair("unknown", "m:repo//:declared", "m:repo//:target"))
        assertNull(map.explorerInsidePair("w:", "unknown", "m:repo//:target"))
        assertNull(map.explorerInsidePair("w:", "m:repo//:internal:one", "m:repo//:target"))
        assertNull(map.explorerInsidePair("w:", "m:repo//:target", "m:repo//:declared"))
        assertNull(map.explorerInsidePair("w:", "m:repo//:imports", "m:repo//:target"))
        assertNull(map.explorerInsidePair("w:", "m:repo//:target", "m:repo//:target"))
    }
}
