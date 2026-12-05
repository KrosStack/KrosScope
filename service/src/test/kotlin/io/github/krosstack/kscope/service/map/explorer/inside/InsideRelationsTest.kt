package io.github.krosstack.kscope.service.map.explorer.inside

import io.github.krosstack.kscope.model.RelationKind
import io.github.krosstack.kscope.service.map.explorer.RelationsWorld
import io.github.krosstack.kscope.service.map.explorer.uses.UsesBorderFixture
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

class InsideRelationsTest {
    @Test
    fun `both ends lift to their boxes and links inside one box do not count`() {
        val world = RelationsWorld()
        val caller = world.symbol(":app", "Caller")
        val local = world.symbol(":app", "Local")
        val target = world.symbol(":one", "Target")
        world.link(caller, target)
        world.link(caller, local)
        val answer = assertNotNull(world.map().explorerInside("w:"))

        assertEquals("w:", answer.node)
        assertEquals("module", answer.mode)
        assertEquals(true, answer.declarable)
        assertEquals(listOf("app", "one"), answer.boxes.map { it.label })
        assertEquals(listOf(0, 1), answer.boxes.map { it.layer })
        val arrow = answer.arrows.single()
        assertEquals("m:repo//:app", arrow.from)
        assertEquals("m:repo//:one", arrow.to)
        assertEquals("plain", arrow.set)
        assertEquals("dashed", arrow.style)
        assertEquals(listOf("1 use"), arrow.counts)
        assertEquals(listOf("undeclared"), arrow.tags.map { it.tag })
    }

    @Test
    fun `imports and co changes never connect boxes`() {
        val world = RelationsWorld()
        val from = world.symbol(":app", "Caller")
        val to = world.symbol(":one", "Target")
        world.link(from, to, RelationKind.IMPORTS)
        world.link(from, to, RelationKind.CO_CHANGES_WITH)
        val answer = assertNotNull(world.map().explorerInside("w:"))

        assertEquals(emptyList(), answer.boxes)
        assertEquals(emptyList(), answer.arrows)
        assertEquals(listOf("app", "declaredOnly", "one", "two"), answer.loose.map { it.label })
    }

    @Test
    fun `a declared pair with no uses has no counts or tags`() {
        val answer = assertNotNull(UsesBorderFixture().map().explorerInside("w:"))
        val arrow = answer.arrows.single { it.from == "m:repo//:declared" }

        assertEquals("m:repo//:target", arrow.to)
        assertEquals("plain", arrow.style)
        assertEquals(emptyList(), arrow.counts)
        assertEquals(emptyList(), arrow.tags)
        assertEquals("declared \u2192 target", arrow.tip)
    }
}
