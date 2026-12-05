package io.github.krosstack.kscope.service.map.explorer.inside

import io.github.krosstack.kscope.model.RelationKind
import io.github.krosstack.kscope.service.map.edge
import io.github.krosstack.kscope.service.map.explorer.RelationsWorld
import io.github.krosstack.kscope.service.map.explorer.link.ExplorerChip
import io.github.krosstack.kscope.service.map.fileOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

class InsideFileRelationsTest {
    @Test
    fun `ignored file dependencies cannot turn a green test source arrow into a production arrow`() {
        val world = RelationsWorld()
        val main = world.symbol(":app", "A")
        val tests = world.testSymbol(":app", "Check")
        world.link(tests, main)
        world.links += edge(fileOf("app/checks/Check.kt"), fileOf("app/main/A.kt"), RelationKind.DEPENDS_ON)
            .copy(subKind = "source-map")
        val answer = assertNotNull(world.map().explorerInside("m:repo//:app"))
        val arrow = answer.arrows.single()

        assertEquals(listOf("checks", "main"), answer.boxes.map { it.label })
        assertEquals(listOf(0, 1), answer.boxes.map { it.layer })
        assertEquals("plain", arrow.set)
        assertEquals("green", arrow.style)
        assertEquals(listOf("1 use"), arrow.counts)
        assertEquals(listOf("tests"), arrow.tags.map { it.tag })
    }

    @Test
    fun `declared file dependencies do not count in file mode`() {
        val world = RelationsWorld()
        world.symbol(":app", "A")
        world.testSymbol(":app", "Check")
        world.links += edge(fileOf("app/main/A.kt"), fileOf("app/checks/Check.kt"), RelationKind.DEPENDS_ON)
            .copy(subKind = "source-map")
        val answer = assertNotNull(world.map().explorerInside("m:repo//:app"))

        assertEquals("file", answer.mode)
        assertEquals(false, answer.declarable)
        assertEquals(emptyList(), answer.boxes)
        assertEquals(listOf("main", "checks"), answer.loose.map { it.label })
        assertEquals(emptyList(), answer.arrows)
        assertEquals(emptyList<ExplorerChip>(), answer.chips)
    }

    @Test
    fun `bindings and other counted links can connect boxes without uses`() {
        val world = RelationsWorld()
        val from = world.symbol(":app", "A")
        val to = world.symbol(":one", "B")
        val generated = world.symbol(":two", "C")
        world.link(from, to, RelationKind.BINDS)
        world.link(to, generated, RelationKind.GENERATES)
        val answer = assertNotNull(world.map().explorerInside("w:"))

        assertEquals(listOf("app", "one", "two"), answer.boxes.map { it.label })
        assertEquals(listOf(listOf("1 binding"), emptyList()), answer.arrows.map { it.counts })
        assertEquals(listOf("plain", "plain"), answer.arrows.map { it.style })
        assertEquals(listOf(emptyList(), emptyList()), answer.arrows.map { it.tags })
    }
}
