package io.github.krosstack.kscope.service.map.explorer.uses.limits

import io.github.krosstack.kscope.service.map.MapJson
import io.github.krosstack.kscope.service.map.explorer.RelationsWorld
import io.github.krosstack.kscope.service.map.explorer.uses.explorerUses
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class UsesWordsTest {
    @Test
    fun `headings count production and tests on their own side`() {
        val world = RelationsWorld()
        val selected = world.symbol(":app", "target")
        val peer = world.symbol(":one", "peer")
        world.link(peer, selected)
        world.link(world.testSymbol(":one", "check"), selected)
        world.link(selected, peer)
        val answer = assertNotNull(world.map().explorerUses("m:repo//:app", selected.id.value))

        assertEquals("Used by 2", answer.usedBy.heading)
        assertEquals("Uses 1", answer.uses.heading)
        assertEquals("+1 test", answer.usedBy.testsChip?.label)
        assertNull(answer.uses.testsChip)
        assertNull(answer.usedBy.empty)
        assertNull(answer.uses.empty)
    }

    @Test
    fun `empty sides have their own heading and nothing and omit absent folds`() {
        val answer = assertNotNull(RelationsWorld().map().explorerUses("m:repo//:app"))

        assertEquals(
            "{\"heading\":\"Used by\",\"groups\":[],\"tests\":[],\"empty\":\"nothing\"}",
            MapJson.encode(answer.usedBy),
        )
        assertEquals(
            "{\"heading\":\"Uses\",\"groups\":[],\"tests\":[],\"empty\":\"nothing\"}",
            MapJson.encode(answer.uses),
        )
    }

    @Test
    fun `outside folds count uses and keep numeric order before formatting`() {
        val world = RelationsWorld()
        val selected = world.symbol(":app", "target")
        repeat(10) { world.open(selected, "many") }
        repeat(2) { world.open(selected, "few") }
        world.open(selected, "one")
        val side = assertNotNull(world.map().explorerUses("m:repo//:app", selected.id.value)).uses

        assertEquals("Uses", side.heading)
        assertNull(side.empty)
        assertEquals(
            "{\"label\":\"+13 outside\",\"names\":[{\"name\":\"many\",\"count\":\"10 uses\"}," +
                "{\"name\":\"few\",\"count\":\"2 uses\"},{\"name\":\"one\",\"count\":\"1 use\"}]}",
            MapJson.encode(assertNotNull(side.outside)),
        )
    }

    @Test
    fun `one outside use has the same fold words and a singular count`() {
        val world = RelationsWorld()
        val selected = world.symbol(":app", "target")
        world.open(selected, "one")
        val side = assertNotNull(world.map().explorerUses("m:repo//:app", selected.id.value)).uses

        assertEquals(
            "{\"label\":\"+1 outside\",\"names\":[{\"name\":\"one\",\"count\":\"1 use\"}]}",
            MapJson.encode(assertNotNull(side.outside)),
        )
    }
}
