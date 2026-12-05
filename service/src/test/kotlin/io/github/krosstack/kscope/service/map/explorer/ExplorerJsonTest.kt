package io.github.krosstack.kscope.service.map.explorer

import io.github.krosstack.kscope.service.map.MapJson
import io.github.krosstack.kscope.service.map.WorkspaceMap
import io.github.krosstack.kscope.service.map.explorer.key.explorerKey
import io.github.krosstack.kscope.service.map.explorer.search.explorerSearch
import io.github.krosstack.kscope.service.map.explorer.selection.explorerSelection
import io.github.krosstack.kscope.service.map.explorer.tree.explorerTree
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ExplorerJsonTest {
    @Test
    fun `tree leaves and blank search omit empty defaults`() {
        val map = WorkspaceMap.empty("demo", Clock.fixed(Instant.parse("2026-01-02T03:04:05Z"), ZoneOffset.UTC))

        assertEquals(
            "{\"root\":{\"id\":\"w:\",\"kind\":\"workspace\",\"label\":\"demo\",\"icon\":\"workspace\"}," +
                "\"readAt\":\"2026-01-02T03:04:05Z\"}",
            MapJson.encode(map.explorerTree()),
        )
        assertEquals("{}", MapJson.encode(map.explorerSearch(" ")))
    }

    @Test
    fun `selection keeps empty file members but omits optional declaration and owner fields`() {
        val fixture = ExplorerFixture()
        val selection = checkNotNull(fixture.map().explorerSelection(fixture.fileId))
        val json = Json.parseToJsonElement(MapJson.encode(selection)).jsonObject
        val subject = json.getValue("subject").jsonObject

        assertTrue(json.getValue("members").jsonArray.isEmpty())
        assertFalse(json.containsKey("owner"))
        assertFalse(subject.containsKey("role"))
        assertFalse(subject.containsKey("proof"))
        assertFalse(subject.containsKey("signature"))
    }

    @Test
    fun `key encodes the roles of the diagram contract`() {
        val key = WorkspaceMap.empty("demo").explorerKey()
        val json = Json.parseToJsonElement(MapJson.encode(key)).jsonObject
        val roles = json.getValue("roles").jsonArray.map { it.jsonObject.getValue("role").jsonPrimitive.content }

        val expected = listOf(
            "ui-function",
            "view-model",
            "database",
            "interface",
            "class",
            "function",
            "property",
            "test",
            "generated",
        )
        assertEquals(expected, roles)
    }
}
