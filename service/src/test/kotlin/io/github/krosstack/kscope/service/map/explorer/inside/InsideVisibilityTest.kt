package io.github.krosstack.kscope.service.map.explorer.inside

import io.github.krosstack.kscope.service.map.explorer.RelationsWorld
import io.github.krosstack.kscope.service.map.explorer.link.ExplorerChip
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

class InsideVisibilityTest {
    @Test
    fun `a hidden intermediate box cannot make a shown arrow a shortcut or add a layer`() {
        val sources = (0..8).map { ":C$it" }
        val world = RelationsWorld(listOf(":A", ":B", ":X", ":Y", ":D") + sources)
        val symbols = world.modules.keys.associateWith { world.symbol(it, "Node") }
        val plain = listOf(":A" to ":B") + sources.flatMap { listOf(it to ":B", it to ":D") }
        val indirect = listOf(":A" to ":X", ":X" to ":B", ":A" to ":Y", ":Y" to ":B")
        (plain + indirect).forEach { (from, to) -> world.link(symbols.getValue(from), symbols.getValue(to)) }
        val map = world.map()
        val first = assertNotNull(map.explorerInside("w:"))
        val all = assertNotNull(map.explorerInside("w:", InsideLimit.ALL))
        val firstLayers = (listOf(":A") + sources).associate { "m:repo//$it" to 0 } +
            mapOf("m:repo//:B" to 1, "m:repo//:D" to 1)

        assertEquals(firstLayers, first.boxes.associate { it.node to it.layer })
        assertEquals(19, first.arrows.size)
        assertEquals(plain.associate { (from, to) -> ("m:repo//$from" to "m:repo//$to") to "plain" }, first.arrowSets())
        assertEquals(listOf(ExplorerChip("all", "all 14")), first.chips)
        assertEquals(
            firstLayers + mapOf("m:repo//:X" to 1, "m:repo//:Y" to 1, "m:repo//:B" to 2),
            all.boxes.associate { it.node to it.layer },
        )
        val allArrows = (plain + indirect).associate { (from, to) ->
            ("m:repo//$from" to "m:repo//$to") to "plain"
        } + (("m:repo//:A" to "m:repo//:B") to "shortcut")
        assertEquals(23, all.arrows.size)
        assertEquals(allArrows, all.arrowSets())
        assertEquals(listOf(ExplorerChip("all", "all 14"), ExplorerChip("shortcuts", "+1 shortcut")), all.chips)
    }

    @Test
    fun `fourteen connected boxes and two loose boxes give an all chip of sixteen`() {
        val paths = (0..12).map { ":n${it.toString().padStart(2, '0')}" }
        val world = RelationsWorld(listOf(":zzHub", ":loose1", ":loose2") + paths)
        val hub = world.symbol(":zzHub", "Hub")
        paths.reversed().forEach { world.link(hub, world.symbol(it, "Target")) }
        val map = world.map()
        val first = assertNotNull(map.explorerInside("w:"))
        val all = assertNotNull(map.explorerInside("w:", InsideLimit.ALL))

        assertEquals(listOf("zzHub") + paths.take(11).map { it.drop(1) }, first.boxes.map { it.label })
        assertEquals(listOf(ExplorerChip("all", "all 16")), first.chips)
        assertEquals(11, first.arrows.size)
        assertEquals(listOf("loose1", "loose2"), first.loose.map { it.label })
        assertEquals(listOf("zzHub") + paths.map { it.drop(1) }, all.boxes.map { it.label })
        assertEquals(13, all.arrows.size)
        assertEquals(listOf(ExplorerChip("all", "all 16")), all.chips)
        assertEquals(first.loose, all.loose)
    }

    @Test
    fun `twelve connected boxes and five loose boxes have no all chip`() {
        val paths = (0..10).map { ":n${it.toString().padStart(2, '0')}" }
        val loose = (0..4).map { ":loose$it" }
        val world = RelationsWorld(listOf(":zzHub") + paths + loose)
        val hub = world.symbol(":zzHub", "Hub")
        paths.forEach { world.link(hub, world.symbol(it, "Target")) }
        val map = world.map()
        val first = assertNotNull(map.explorerInside("w:"))
        val all = assertNotNull(map.explorerInside("w:", InsideLimit.ALL))

        assertEquals(listOf("zzHub") + paths.map { it.drop(1) }, first.boxes.map { it.label })
        assertEquals(loose.map { it.drop(1) }, first.loose.map { it.label })
        assertEquals(11, first.arrows.size)
        assertEquals(emptyList<ExplorerChip>(), first.chips)
        assertEquals(first, all)
    }

    @Test
    fun `arrows to a hidden box are absent and add nothing to the tests and shortcuts chips`() {
        val paths = (0..13).map { ":n${it.toString().padStart(2, '0')}" }
        val world = RelationsWorld(paths)
        val symbols = paths.map { world.symbol(it, "Node") }
        symbols.zipWithNext().forEach { (from, to) -> world.link(from, to) }
        world.link(symbols.first(), symbols.last())
        world.link(world.testSymbol(paths[1], "Check"), symbols.last())
        val map = world.map()
        val first = assertNotNull(map.explorerInside("w:"))
        val all = assertNotNull(map.explorerInside("w:", InsideLimit.ALL))

        assertEquals(paths.take(12).map { it.drop(1) }, first.boxes.map { it.label })
        assertEquals((0..11).toList(), first.boxes.map { it.layer })
        assertEquals(11, first.arrows.size)
        assertEquals(listOf("plain"), first.arrows.map { it.set }.distinct())
        assertEquals(listOf(ExplorerChip("all", "all 14")), first.chips)
        assertEquals(15, all.arrows.size)
        assertEquals(
            listOf(
                ExplorerChip("all", "all 14"),
                ExplorerChip("tests", "+1 test"),
                ExplorerChip("shortcuts", "+1 shortcut"),
            ),
            all.chips,
        )
    }

    @Test
    fun `loose boxes all remain in tree order even beyond twelve`() {
        val paths = (0..14).map { ":m${it.toString().padStart(2, '0')}" }
        val answer = assertNotNull(RelationsWorld(paths.reversed()).map().explorerInside("w:"))

        assertEquals(emptyList(), answer.boxes)
        assertEquals(paths.map { it.drop(1) }, answer.loose.map { it.label })
        assertEquals(emptyList(), answer.arrows)
        assertEquals(emptyList<ExplorerChip>(), answer.chips)
        assertEquals(List(15) { null }, answer.loose.map { it.layer })
    }

    @Test
    fun `connected box selection breaks equal degrees by case insensitive label and then id`() {
        val paths = (0..10).map { ":n$it" } + listOf(":Z", ":a", ":A")
        val world = RelationsWorld(listOf(":hub") + paths)
        val hub = world.symbol(":hub", "Hub")
        paths.forEach { world.link(hub, world.symbol(it, "Target")) }
        val answer = assertNotNull(world.map().explorerInside("w:"))

        assertEquals(
            listOf("hub", "A", "a", "n0", "n1", "n10", "n2", "n3", "n4", "n5", "n6", "n7"),
            answer.boxes.map { it.label },
        )
        assertEquals(listOf(ExplorerChip("all", "all 15")), answer.chips)
    }

    private fun ExplorerInside.arrowSets(): Map<Pair<String, String>, String> =
        arrows.associate { (it.from to it.to) to it.set }
}
