package io.github.krosstack.kscope.service.map.explorer.search

import io.github.krosstack.kscope.service.map.MapJson
import io.github.krosstack.kscope.service.map.explorer.ExplorerFixture
import io.github.krosstack.kscope.service.map.explorer.RelationsWorld
import io.github.krosstack.kscope.service.map.explorer.link.RowLimit
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull

class SearchLimitsTest {
    @Test
    fun `all expands code file and module groups independently to the hard limit`() {
        val world = RelationsWorld(List(201) { ":match$it" })
        world.modules.keys.forEachIndexed { position, module -> world.symbol(module, "match$position") }
        val map = world.map()
        val first = map.explorerSearch("match")
        val all = map.explorerSearch("match", RowLimit.ALL)

        assertEquals(listOf("Code", "Files", "Modules"), first.groups.map { it.title })
        first.groups.forEach { group ->
            assertEquals(6, group.hits.size)
            assertEquals("+195 more", group.more)
        }
        all.groups.forEach { group ->
            assertEquals(200, group.hits.size)
            assertNull(group.more)
            assertEquals("The list was cut at 200 hits.", group.cut)
            assertEquals(
                setOf("title", "hits", "cut"),
                Json.parseToJsonElement(MapJson.encode(group)).jsonObject.keys,
            )
        }
    }

    @Test
    fun `each search group shows six or seven hits and all stops at two hundred`() {
        val fixture = ExplorerFixture()
        listOf(0, 6, 7, 8, 200, 201).forEach { size ->
            val map = fixture.map(List(size) { fixture.symbol("match$it") })
            val first = map.explorerSearch("match").groups.singleOrNull()
            val all = map.explorerSearch("match", RowLimit.ALL).groups.singleOrNull()

            assertEquals(if (size > 7) 6 else size, first?.hits?.size ?: 0)
            assertEquals(size.coerceAtMost(200), all?.hits?.size ?: 0)
            assertEquals(if (size > 7) "+${size - 6} more" else null, first?.more)
            assertNull(all?.more)
            assertEquals(if (size > 200) "The list was cut at 200 hits." else null, all?.cut)
        }
    }

    @Test
    fun `search JSON prints button text and leaves absent more and cut out`() {
        val fixture = ExplorerFixture()
        val map = fixture.map(List(8) { fixture.symbol("match$it") })
        val group = map.explorerSearch("match").groups.single()

        assertEquals(setOf("title", "hits", "more"), Json.parseToJsonElement(MapJson.encode(group)).jsonObject.keys)
        val all = map.explorerSearch("match", RowLimit.ALL).groups.single()
        val json = Json.parseToJsonElement(MapJson.encode(all)).jsonObject
        assertFalse("more" in json)
        assertFalse("cut" in json)
    }
}
