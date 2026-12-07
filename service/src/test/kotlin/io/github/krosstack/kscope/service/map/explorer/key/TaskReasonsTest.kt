package io.github.krosstack.kscope.service.map.explorer.key

import io.github.krosstack.kscope.retrieval.SignalKind
import io.github.krosstack.kscope.service.map.MapJson
import io.github.krosstack.kscope.service.map.explorer.task.describe
import io.github.krosstack.kscope.service.map.sampleMap
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlin.test.Test
import kotlin.test.assertEquals

class TaskReasonsTest {
    @Test
    fun `key gives every task reason its plain words and measured meaning`() {
        val reasons = sampleMap().explorerKey().pictures.getValue("tasks").filter { it.id != "file" }

        assertEquals(SignalKind.entries.map(::describe).map { it.reason }, reasons.map { it.id })
        assertEquals(
            listOf(
                "declaration matches",
                "file text matches",
                "linked to matches",
                "kind matches",
                "changed often",
                "exact mention",
                "tests matching code",
                "uses matching code",
                "matches the task",
                "similar meaning",
            ),
            reasons.map { it.name },
        )
        assertEquals(
            listOf(
                "Declaration text matches the task.",
                "The file's path or content matches the task.",
                "This file connects to files that match the task.",
                "The file contains a kind of declaration suggested by the task.",
                "This file has changed more often than other files that match the task.",
                "A name or path in the task leads to this file.",
                "This test covers files that match the task.",
                "This test uses code in files that match the task.",
                "The test file itself matches the task.",
                "The file has a similar meaning to the task.",
            ),
            reasons.map { it.sentence },
        )
    }

    @Test
    fun `key JSON nests task reasons in pictures and preserves role fields`() {
        val json = Json.parseToJsonElement(MapJson.encode(sampleMap().explorerKey())).jsonObject

        assertEquals(setOf("roles", "pictures"), json.keys)
        assertEquals(
            setOf("id", "name", "sentence"),
            json.getValue("pictures").jsonObject.getValue("tasks").jsonArray.first().jsonObject.keys,
        )
    }
}
