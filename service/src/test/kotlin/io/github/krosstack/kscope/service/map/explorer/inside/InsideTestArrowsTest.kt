package io.github.krosstack.kscope.service.map.explorer.inside

import io.github.krosstack.kscope.model.EvidenceClass
import io.github.krosstack.kscope.model.NodeRef
import io.github.krosstack.kscope.model.RelationKind
import io.github.krosstack.kscope.service.map.edge
import io.github.krosstack.kscope.service.map.explorer.RelationsWorld
import io.github.krosstack.kscope.service.map.explorer.link.ExplorerChip
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

class InsideTestArrowsTest {
    @Test
    fun `a production declaration from a test only box is a plain green arrow`() {
        val world = RelationsWorld()
        world.testSymbol(":app", "Check")
        world.symbol(":one", "Target")
        world.links += edge(
            NodeRef.OfModule(world.modules.getValue(":app").id),
            NodeRef.OfModule(world.modules.getValue(":one").id),
            RelationKind.DEPENDS_ON,
        ).copy(evidenceClass = EvidenceClass.BUILD_MODEL, attributes = mapOf("configuration" to "implementation"))
        val answer = assertNotNull(world.map().explorerInside("w:"))
        val arrow = answer.arrows.single()

        assertEquals(listOf(true, false), answer.boxes.map { it.isTestOnly })
        assertEquals("plain", arrow.set)
        assertEquals("green", arrow.style)
        assertEquals(emptyList(), arrow.counts)
        assertEquals(emptyList(), arrow.tags)
        assertEquals(emptyList<ExplorerChip>(), answer.chips)
    }

    @Test
    fun `a test configuration declaration alone is a test arrow with no use count`() {
        val world = RelationsWorld()
        val app = world.symbol(":app", "A")
        val one = world.symbol(":one", "B")
        world.link(app, one)
        world.links += edge(
            NodeRef.OfModule(world.modules.getValue(":one").id),
            NodeRef.OfModule(world.modules.getValue(":app").id),
            RelationKind.DEPENDS_ON,
        ).copy(evidenceClass = EvidenceClass.BUILD_MODEL, attributes = mapOf("configuration" to "testImplementation"))
        val answer = assertNotNull(world.map().explorerInside("w:"))
        val test = answer.arrows.single { it.set == "test" }

        assertEquals(listOf(0, 1), answer.boxes.map { it.layer })
        assertEquals(emptyList(), answer.parts)
        assertEquals("green", test.style)
        assertEquals(emptyList(), test.counts)
        assertEquals(listOf("tests"), test.tags.map { it.tag })
        assertEquals(listOf(ExplorerChip("tests", "+1 test")), answer.chips)
    }

    @Test
    fun `a reverse test arrow moves no box and makes no cycle`() {
        val world = RelationsWorld()
        val app = world.symbol(":app", "A")
        val one = world.symbol(":one", "B")
        val tests = world.testSymbol(":one", "Check")
        world.link(app, one)
        world.link(tests, app)
        val answer = assertNotNull(world.map().explorerInside("w:"))

        assertEquals(listOf("app", "one"), answer.boxes.map { it.label })
        assertEquals(listOf(0, 1), answer.boxes.map { it.layer })
        assertEquals(emptyList(), answer.parts)
        assertEquals(listOf("plain", "test"), answer.arrows.map { it.set })
        assertEquals(listOf("dashed", "green"), answer.arrows.map { it.style })
        assertEquals(listOf("undeclared", "tests"), answer.arrows.last().tags.map { it.tag })
        assertEquals(listOf(ExplorerChip("tests", "+1 test")), answer.chips)
    }

    @Test
    fun `an arrow from a box holding only test lines is plain green and moves its dependency`() {
        val world = RelationsWorld()
        val tests = world.testSymbol(":app", "Check")
        val one = world.symbol(":one", "B")
        val two = world.symbol(":two", "C")
        world.link(tests, two)
        world.link(two, one)
        val answer = assertNotNull(world.map().explorerInside("w:"))

        assertEquals(listOf("app", "two", "one"), answer.boxes.map { it.label })
        assertEquals(listOf(0, 1, 2), answer.boxes.map { it.layer })
        assertEquals(listOf(true, false, false), answer.boxes.map { it.isTestOnly })
        assertEquals(listOf("plain", "plain"), answer.arrows.map { it.set })
        assertEquals(listOf("green", "dashed"), answer.arrows.map { it.style })
        assertEquals(emptyList<ExplorerChip>(), answer.chips)
    }

    @Test
    fun `test links alone leave mixed production boxes loose and have no drawable test chip`() {
        val world = RelationsWorld()
        world.symbol(":app", "Production")
        val tests = world.testSymbol(":app", "Check")
        world.link(tests, world.symbol(":one", "Target"))
        val answer = assertNotNull(world.map().explorerInside("w:"))

        assertEquals(emptyList(), answer.boxes)
        assertEquals(listOf("app", "declaredOnly", "one", "two"), answer.loose.map { it.label })
        assertEquals(emptyList(), answer.arrows)
        assertEquals(emptyList<ExplorerChip>(), answer.chips)
    }
}
