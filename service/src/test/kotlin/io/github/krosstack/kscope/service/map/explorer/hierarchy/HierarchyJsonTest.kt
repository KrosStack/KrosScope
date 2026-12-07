package io.github.krosstack.kscope.service.map.explorer.hierarchy

import io.github.krosstack.kscope.diagram.flow.role.Role
import io.github.krosstack.kscope.service.map.MapJson
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlin.test.Test
import kotlin.test.assertEquals

class HierarchyJsonTest {
    private val boxFields = setOf("symbol", "node", "name", "role", "where", "word", "isLikely", "isOutside", "icon")

    @Test
    fun `hierarchy pins every field of the answer levels boxes and overrides`() {
        val box = fullBox()
        val level = HierarchyLevel(listOf(box), "extends")
        val group = HierarchyOverride(
            symbol = "run",
            node = "f:run",
            name = "run",
            role = Role.FUNCTION,
            count = "1 override",
            others = listOf(box),
        )
        val answer = ExplorerHierarchy(
            above = level,
            here = box,
            below = level,
            overrides = listOf(group),
            overriding = listOf(group),
            overridesTitle = "1 member overridden",
            overridingTitle = "1 overriding member",
        )
        val json = Json.parseToJsonElement(MapJson.encode(answer)).jsonObject

        assertEquals(
            setOf("above", "here", "below", "overrides", "overriding", "overridesTitle", "overridingTitle"),
            json.keys,
        )
        listOf("above", "below").forEach { key ->
            val encoded = json.getValue(key).jsonObject
            assertEquals(setOf("word", "boxes"), encoded.keys)
            assertEquals(boxFields, encoded.getValue("boxes").jsonArray.single().jsonObject.keys)
        }
        assertEquals(boxFields, json.getValue("here").jsonObject.keys)
        listOf("overrides", "overriding").forEach { key ->
            val encoded = json.getValue(key).jsonArray.single().jsonObject
            assertEquals(setOf("symbol", "node", "name", "role", "count", "others"), encoded.keys)
            assertEquals(boxFields, encoded.getValue("others").jsonArray.single().jsonObject.keys)
        }
    }

    private fun fullBox() = HierarchyBox(
        name = "Subject",
        symbol = "subject",
        node = "f:subject",
        role = Role.CLASS,
        where = ":app",
        isLikely = true,
        isOutside = true,
        word = "extends",
        icon = "library",
    )
}
