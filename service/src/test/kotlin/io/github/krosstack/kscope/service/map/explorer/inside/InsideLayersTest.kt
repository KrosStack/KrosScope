package io.github.krosstack.kscope.service.map.explorer.inside

import io.github.krosstack.kscope.service.map.explorer.RelationsWorld
import io.github.krosstack.kscope.service.map.explorer.link.ExplorerChip
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

class InsideLayersTest {
    @Test
    fun `a diamond puts the two middle boxes together and the shared dependency below`() {
        val world = RelationsWorld()
        val top = world.symbol(":app", "Top")
        val left = world.symbol(":one", "Left")
        val right = world.symbol(":two", "Right")
        val bottom = world.symbol(":declaredOnly", "Bottom")
        world.link(top, left)
        world.link(top, right)
        world.link(left, bottom)
        world.link(right, bottom)
        val answer = assertNotNull(world.map().explorerInside("w:"))

        assertEquals(listOf("app", "one", "two", "declaredOnly"), answer.boxes.map { it.label })
        assertEquals(listOf(0, 1, 1, 2), answer.boxes.map { it.layer })
        assertEquals(emptyList(), answer.parts)
        assertEquals(emptyList<ExplorerChip>(), answer.chips)
    }

    @Test
    fun `a box with nothing above it moves down beside the other box using its dependency`() {
        val world = RelationsWorld()
        val top = world.symbol(":app", "Top")
        val middle = world.symbol(":one", "Middle")
        val peer = world.symbol(":declaredOnly", "Peer")
        val bottom = world.symbol(":two", "Bottom")
        world.link(top, middle)
        world.link(middle, bottom)
        world.link(peer, bottom)
        val answer = assertNotNull(world.map().explorerInside("w:"))

        assertEquals(listOf("app", "declaredOnly", "one", "two"), answer.boxes.map { it.label })
        assertEquals(listOf(0, 1, 1, 2), answer.boxes.map { it.layer })
        assertEquals(emptyList(), answer.parts)
    }

    @Test
    fun `a chain puts each dependency below its dependent and flags its shortcut`() {
        val world = RelationsWorld()
        val a = world.symbol(":app", "A")
        val b = world.symbol(":one", "B")
        val c = world.symbol(":two", "C")
        world.link(a, b)
        world.link(b, c)
        world.link(a, c)
        val answer = assertNotNull(world.map().explorerInside("w:"))

        assertEquals(listOf("app", "one", "two"), answer.boxes.map { it.label })
        assertEquals(listOf(0, 1, 2), answer.boxes.map { it.layer })
        assertEquals(listOf("plain", "shortcut", "plain"), answer.arrows.map { it.set })
        assertEquals(listOf(ExplorerChip("shortcuts", "+1 shortcut")), answer.chips)
        assertEquals(emptyList(), answer.parts)
    }

    @Test
    fun `mutually dependent boxes occupy consecutive layers in one part with no shortcut`() {
        val world = RelationsWorld()
        val a = world.symbol(":app", "A")
        val b = world.symbol(":one", "B")
        world.link(a, b)
        world.link(b, a)
        val answer = assertNotNull(world.map().explorerInside("w:"))

        assertEquals(listOf(0, 1), answer.boxes.map { it.layer })
        assertEquals(listOf(0, 0), answer.boxes.map { it.part })
        assertEquals(listOf(InsidePart(0, listOf("m:repo//:app", "m:repo//:one"))), answer.parts)
        assertEquals(listOf("plain", "plain"), answer.arrows.map { it.set })
        assertEquals(emptyList<ExplorerChip>(), answer.chips)
    }
}
