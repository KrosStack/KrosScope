package io.github.krosstack.kscope.service.map.explorer.task

import io.github.krosstack.kscope.service.map.MapJson
import io.github.krosstack.kscope.service.map.explorer.selection.explorerSelection
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

class TaskContractTest {
    @Test
    fun `JSON now includes declaration roles and omits default limits`() {
        val fixture = TaskFixture()
        val result = fixture.result(listOf(fixture.file(fixture.first))).copy(tests = emptyList())
        val answer = TaskAnswer(fixture.map.explorer).of(result)
        val json = Json.parseToJsonElement(MapJson.encode(answer)).jsonObject
        val group = json.getValue("groups").jsonArray.single().jsonObject
        val row = group.getValue("rows").jsonArray.single().jsonObject
        val declaration = row.getValue("declarations").jsonArray.first().jsonObject

        assertEquals(setOf("query", "groups"), json.keys)
        assertEquals(setOf("module", "rows"), group.keys)
        assertEquals(setOf("node", "name", "icon", "reasons", "declarations"), row.keys)
        assertEquals(setOf("node", "symbol", "name", "role"), declaration.keys)
        answer.groups.single().rows.single().declarations.forEach { entry ->
            assertNotNull(fixture.map.explorerSelection(entry.node, entry.symbol))
        }
    }

    @Test
    fun `ranked tests now merge both reason lists while retaining their rank position`() {
        val fixture = TaskFixture()
        val result = fixture.result(listOf(fixture.file(fixture.test), fixture.file(fixture.first)))
        val answer = TaskAnswer(fixture.map.explorer).of(result)

        assertEquals(listOf("First.kt"), answer.groups.single().rows.map { it.name })
        assertEquals(listOf("checksFirst.kt"), answer.tests.single().rows.map { it.name })
        assertEquals(listOf("declaration matches", "uses matching code"), answer.tests.single().rows.single().reasons)
        val onlyRanked = result.copy(tests = emptyList())
        val ranked = TaskAnswer(fixture.map.explorer).of(onlyRanked)
        assertEquals(listOf("declaration matches"), ranked.tests.single().rows.single().reasons)
        val productionOnly = fixture.result(listOf(fixture.file(fixture.second))).copy(tests = emptyList())
        assertEquals(emptyList(), TaskAnswer(fixture.map.explorer).of(productionOnly).tests)
    }
}
