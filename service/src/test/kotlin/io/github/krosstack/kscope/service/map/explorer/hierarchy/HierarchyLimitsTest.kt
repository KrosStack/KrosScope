package io.github.krosstack.kscope.service.map.explorer.hierarchy

import io.github.krosstack.kscope.model.RelationKind
import io.github.krosstack.kscope.service.map.MapJson
import io.github.krosstack.kscope.service.map.explorer.RelationsWorld
import io.github.krosstack.kscope.service.map.explorer.link.RowLimit
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class HierarchyLimitsTest {
    @Test
    fun `family sides show nine or ten boxes and all removes the fold`() {
        listOf(0, 9, 10, 11).forEach { size ->
            val world = RelationsWorld()
            val selected = world.symbol(":app", "Subject", "kotlin.class")
            repeat(size) { position ->
                world.link(selected, world.symbol(":one", "Parent$position", "kotlin.class"), RelationKind.EXTENDS)
                world.link(world.symbol(":two", "Child$position", "kotlin.class"), selected, RelationKind.EXTENDS)
            }
            val map = world.map()
            val first = assertNotNull(map.explorerHierarchy(selected.id.value))
            val all = assertNotNull(map.explorerHierarchy(selected.id.value, RowLimit.ALL))

            listOf(first.above, first.below).forEach { level ->
                assertEquals(if (size > 10) 9 else size, level.boxes.size)
                assertEquals(if (size > 10) "+2 more" else null, level.more)
                if (size > 10) {
                    val json = Json.parseToJsonElement(MapJson.encode(level)).jsonObject
                    assertEquals(setOf("boxes", "word", "more"), json.keys)
                }
            }
            listOf(all.above, all.below).forEach { level ->
                assertEquals(size, level.boxes.size)
                assertNull(level.more)
            }
        }
    }

    @Test
    fun `override headings count selected members rather than peers`() {
        val world = RelationsWorld()
        val selected = world.symbol(":app", "Subject", "kotlin.class")
        val member = world.symbol(":app", "run", owner = selected)
        repeat(3) { position ->
            val parent = world.symbol(":two", "Parent$position", "kotlin.interface")
            val child = world.symbol(":one", "Child$position", "kotlin.class")
            world.link(selected, parent, RelationKind.IMPLEMENTS)
            world.link(child, selected, RelationKind.EXTENDS)
            world.link(world.symbol(":one", "run", owner = child), member, RelationKind.OVERRIDES)
            world.link(member, world.symbol(":two", "run", owner = parent), RelationKind.OVERRIDES)
        }
        val answer = assertNotNull(world.map().explorerHierarchy(selected.id.value))

        assertEquals("1 member overridden", answer.overridesTitle)
        assertEquals("1 overriding member", answer.overridingTitle)
        assertEquals("3 overrides", answer.overrides.single().count)
        assertEquals("3 overridden", answer.overriding.single().count)
    }

    @Test
    fun `empty hierarchy JSON omits headings and more`() {
        val world = RelationsWorld()
        val selected = world.symbol(":app", "Alone", "kotlin.class")
        val answer = assertNotNull(world.map().explorerHierarchy(selected.id.value))
        val json = Json.parseToJsonElement(MapJson.encode(answer))

        assertEquals(setOf("above", "here", "below", "overrides", "overriding"), json.jsonObject.keys)
        assertEquals(setOf("boxes"), json.jsonObject.getValue("above").jsonObject.keys)
    }
}
