package io.github.krosstack.kscope.service.map.explorer.uses.limits

import io.github.krosstack.kscope.service.map.MapJson
import io.github.krosstack.kscope.service.map.explorer.RelationsWorld
import io.github.krosstack.kscope.service.map.explorer.link.RowLimit
import io.github.krosstack.kscope.service.map.explorer.uses.explorerUses
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class UsesLimitsTest {
    @Test
    fun `each group on both sides folds independently and tests chip counts every test row`() {
        val world = RelationsWorld()
        val selected = world.symbol(":app", "target")
        repeat(8) { position ->
            listOf(":one", ":two").forEach { module ->
                val peer = world.symbol(module, "peer$position")
                val test = world.testSymbol(module, "test$position")
                world.link(selected, peer)
                world.link(peer, selected)
                world.link(test, selected)
                world.link(selected, test)
            }
        }
        val map = world.map()
        val first = assertNotNull(map.explorerUses("m:repo//:app", selected.id.value))
        val all = assertNotNull(map.explorerUses("m:repo//:app", selected.id.value, RowLimit.ALL))

        listOf(first.usedBy, first.uses).forEach { side ->
            val chip = assertNotNull(side.testsChip)
            assertEquals(if (side == first.usedBy) "Used by 32" else "Uses 32", side.heading)
            assertEquals("+16 tests", chip.label)
            assertEquals("tests", chip.id)
            (side.groups + side.tests).forEach { group ->
                assertEquals(6, group.rows.size)
                assertEquals("+2 more", group.more)
            }
        }
        listOf(all.usedBy, all.uses).forEach { side ->
            (side.groups + side.tests).forEach { group ->
                assertEquals(8, group.rows.size)
                assertNull(group.more)
            }
        }
    }

    @Test
    fun `uses JSON prints chip and more labels and omits them when absent`() {
        val world = RelationsWorld()
        val selected = world.symbol(":app", "target")
        repeat(8) { world.link(world.testSymbol(":one", "test$it"), selected) }
        val map = world.map()
        val first = assertNotNull(map.explorerUses("m:repo//:app", selected.id.value))
        val json = Json.parseToJsonElement(MapJson.encode(first)).jsonObject
        val side = json.getValue("usedBy").jsonObject

        assertEquals(setOf("id", "label"), side.getValue("testsChip").jsonObject.keys)
        assertEquals(
            "+2 more",
            side.getValue("tests").jsonArray.single().jsonObject["more"]?.jsonPrimitive?.content,
        )
        assertFalse("testsChip" in json.getValue("uses").jsonObject)
        val all = assertNotNull(map.explorerUses("m:repo//:app", selected.id.value, RowLimit.ALL))
        assertFalse("more" in Json.parseToJsonElement(MapJson.encode(all.usedBy.tests.single())).jsonObject)
    }
}
