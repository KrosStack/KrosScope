package io.github.krosstack.kscope.service.map.explorer.uses

import io.github.krosstack.kscope.diagram.flow.role.Role
import io.github.krosstack.kscope.diagram.relation.RelationTag
import io.github.krosstack.kscope.service.map.MapJson
import io.github.krosstack.kscope.service.map.explorer.link.ExplorerChip
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlin.test.Test
import kotlin.test.assertEquals

class UsesJsonTest {
    @Test
    fun `uses pins every field of both sides groups rows tags and outside names`() {
        val row = UsesRow(
            name = "run",
            counts = listOf("1 use"),
            tags = listOf(RelationTag(tag = "overrides", title = "overrides")),
            node = "file",
            symbol = "run",
            role = Role.FUNCTION,
            icon = "file",
        )
        val group = UsesGroup(rows = listOf(row), module = ":app", repository = "Example")
        val side = UsesSide(
            "Used by 2",
            listOf(group),
            listOf(group),
            UsesOutside("+1 outside", listOf(OutsideName("Library", "1 use"))),
            ExplorerChip("tests", "+1 test"),
        )
        val json = Json.parseToJsonElement(MapJson.encode(ExplorerUses(side, side.copy(heading = "Uses 2")))).jsonObject

        assertEquals(setOf("usedBy", "uses"), json.keys)
        json.values.forEach { value ->
            val encoded = value.jsonObject
            assertEquals(setOf("heading", "groups", "tests", "outside", "testsChip"), encoded.keys)
            listOf("groups", "tests").forEach { key ->
                assertGroup(encoded.getValue(key).jsonArray.single().jsonObject)
            }
            val outside = encoded.getValue("outside").jsonObject
            assertEquals(setOf("label", "names"), outside.keys)
            assertEquals(setOf("name", "count"), outside.getValue("names").jsonArray.single().jsonObject.keys)
        }
    }

    private fun assertGroup(group: JsonObject) {
        assertEquals(setOf("module", "repository", "rows"), group.keys)
        val row = group.getValue("rows").jsonArray.single().jsonObject
        assertEquals(setOf("node", "symbol", "name", "role", "icon", "counts", "tags"), row.keys)
        assertEquals(setOf("tag", "title"), row.getValue("tags").jsonArray.single().jsonObject.keys)
    }
}
