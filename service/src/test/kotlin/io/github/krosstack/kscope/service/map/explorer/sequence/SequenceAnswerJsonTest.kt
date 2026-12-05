package io.github.krosstack.kscope.service.map.explorer.sequence

import io.github.krosstack.kscope.service.map.MapJson
import io.github.krosstack.kscope.service.map.explorer.flow.FlowAnswersFixture
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

class SequenceAnswerJsonTest {
    @Test
    fun `sequence JSON separates note rows from messages and omits false dashed and absent places`() {
        val fixture = FlowAnswersFixture()
        val map = fixture.world.map()
        val answer = assertNotNull(map.explorerSequence(fixture.node(fixture.root), fixture.root.id.value))
        val json = Json.parseToJsonElement(MapJson.encode(answer)).jsonObject
        val rows = json.getValue("steps").jsonArray.map { it.jsonObject }
        val note = rows.single { "note" in it }
        val call = rows.first { it["kind"]?.jsonPrimitive?.content == "calls" }
        val callback = rows.single { it["kind"]?.jsonPrimitive?.content == "passes" }
        val participant = json.getValue("participants").jsonArray.first().jsonObject

        assertEquals(setOf("title", "participants", "steps", "notes"), json.keys)
        assertEquals(setOf("note", "beside", "outsideNames", "icon"), note.keys)
        assertEquals("leaves the project: launch, put, close, flush +1", note.getValue("note").jsonPrimitive.content)
        assertEquals(setOf("from", "to", "text", "kind", "node", "symbol", "role"), call.keys)
        assertEquals(setOf("from", "to", "text", "kind", "isDashed", "node", "symbol", "role"), callback.keys)
        assertEquals("true", callback.getValue("isDashed").jsonPrimitive.content)
        assertEquals(setOf("key", "label", "band", "node", "symbol", "role"), participant.keys)
    }
}
