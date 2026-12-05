package io.github.krosstack.kscope.service.map.explorer.inside

import io.github.krosstack.kscope.model.EvidenceClass
import io.github.krosstack.kscope.model.NodeRef
import io.github.krosstack.kscope.model.RelationKind
import io.github.krosstack.kscope.service.map.edge
import io.github.krosstack.kscope.service.map.explorer.RelationsWorld
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

class InsideStylesTest {
    @Test
    fun `declared uses are plain at nineteen and heavy from exactly twenty`() {
        val world = RelationsWorld()
        val from = world.symbol(":app", "Caller")
        val to = world.symbol(":one", "Target")
        world.links += edge(
            NodeRef.OfModule(world.modules.getValue(":app").id),
            NodeRef.OfModule(world.modules.getValue(":one").id),
            RelationKind.DEPENDS_ON,
        ).copy(evidenceClass = EvidenceClass.BUILD_MODEL, attributes = mapOf("configuration" to "implementation"))
        repeat(19) { world.link(from, to) }
        val nineteen = assertNotNull(world.map().explorerInside("w:")).arrows.single()
        world.link(from, to)
        val twenty = assertNotNull(world.map().explorerInside("w:")).arrows.single()

        assertEquals("plain", nineteen.style)
        assertEquals(listOf("19 uses"), nineteen.counts)
        assertEquals("heavy", twenty.style)
        assertEquals(listOf("20 uses"), twenty.counts)
        assertEquals(emptyList(), twenty.tags)
    }

    @Test
    fun `undeclared beats heavy and tips use displayed box labels and grouped counts`() {
        val world = RelationsWorld(listOf(":feature:one", ":core:two"))
        val from = world.symbol(":feature:one", "Caller")
        val to = world.symbol(":core:two", "Target")
        repeat(1_052) { world.link(from, to) }
        world.link(from, to, RelationKind.BINDS)
        val arrow = assertNotNull(world.map().explorerInside("w:")).arrows.single()

        assertEquals("dashed", arrow.style)
        assertEquals(listOf("1,052 uses", "1 binding"), arrow.counts)
        assertEquals(listOf("undeclared"), arrow.tags.map { it.tag })
        assertEquals("feature \u2192 core \u00b7 1,052 uses \u00b7 1 binding \u00b7 undeclared", arrow.tip)
    }

    @Test
    fun `test tips include both tag names and green takes priority over dashed and heavy`() {
        val world = RelationsWorld()
        world.symbol(":app", "Production")
        val test = world.testSymbol(":app", "Check")
        val one = world.symbol(":one", "One")
        val two = world.symbol(":two", "Two")
        world.link(one, two)
        world.link(two, world.symbol(":app", "Other"))
        repeat(20) { world.link(test, one) }
        val arrow = assertNotNull(world.map().explorerInside("w:")).arrows.single { it.set == "test" }

        assertEquals("green", arrow.style)
        assertEquals(listOf("undeclared", "tests"), arrow.tags.map { it.tag })
        assertEquals("app \u2192 one \u00b7 20 uses \u00b7 undeclared \u00b7 tests", arrow.tip)
    }
}
