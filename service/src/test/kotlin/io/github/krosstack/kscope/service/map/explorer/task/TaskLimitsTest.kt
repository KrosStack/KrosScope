package io.github.krosstack.kscope.service.map.explorer.task

import io.github.krosstack.kscope.retrieval.SignalKind
import io.github.krosstack.kscope.service.map.MapJson
import io.github.krosstack.kscope.service.map.explorer.RelationsWorld
import io.github.krosstack.kscope.service.map.explorer.link.RowLimit
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlin.test.Test
import kotlin.test.assertEquals

class TaskLimitsTest {
    private val fixture = TaskFixture()

    @Test
    fun `the first six production files are selected across modules before grouping`() {
        val world = RelationsWorld()
        val first = (1..4).map { world.symbol(":two", "First$it") }
        val second = (1..8).map { world.symbol(":one", "Second$it") }
        val last = world.symbol(":declaredOnly", "Last")
        val files = (first + second + last).map { fixture.file(it) }
        val result = taskResult(files)
        val builder = TaskAnswer(world.map().explorer)
        val answer = builder.of(result)
        val all = builder.of(result, RowLimit.ALL)

        assertEquals(listOf(":two", ":one"), answer.groups.map { it.module })
        assertEquals(listOf(4, 2), answer.groups.map { it.rows.size })
        assertEquals(
            (first + second.take(2)).map { "${it.name}.kt" },
            answer.groups.flatMap { it.rows }.map { it.name },
        )
        assertEquals("+7 more", answer.more)
        assertEquals(null, answer.moreTests)
        assertEquals(listOf(":two", ":one", ":declaredOnly"), all.groups.map { it.module })
        assertEquals(13, all.groups.sumOf { it.rows.size })
        assertEquals(null, all.more)
        assertEquals(setOf("query", "groups", "more"), Json.parseToJsonElement(MapJson.encode(answer)).jsonObject.keys)
        assertEquals(setOf("query", "groups"), Json.parseToJsonElement(MapJson.encode(all)).jsonObject.keys)
    }

    @Test
    fun `tests have their own six file budget with ranked tests before covering only tests`() {
        val world = RelationsWorld()
        val production = (1..12).map { world.symbol(":app", "File$it") }
        val ranked = (1..4).map { world.testSymbol(":two", "ZTest$it") }
        val covering = (1..9).map { world.testSymbol(":one", "ATest$it") }
        val result = taskResult((production + ranked).map { fixture.file(it) }).copy(
            tests = (covering + ranked.reversed()).map { fixture.file(it, SignalKind.TEST_REFERENCE) },
        )
        val builder = TaskAnswer(world.map().explorer)
        val answer = builder.of(result)
        val all = builder.of(result, RowLimit.ALL)

        assertEquals(6, answer.groups.sumOf { it.rows.size })
        assertEquals(listOf(":two", ":one"), answer.tests.map { it.module })
        assertEquals(
            (ranked + covering.take(2)).map { "${it.name}.kt" },
            answer.tests.flatMap { it.rows }.map { it.name },
        )
        assertEquals("+6 more", answer.more)
        assertEquals("+7 more", answer.moreTests)
        assertEquals(13, all.tests.sumOf { it.rows.size })
        assertEquals(null, all.moreTests)
        assertEquals(
            setOf("query", "groups", "tests", "more", "moreTests"),
            Json.parseToJsonElement(MapJson.encode(answer)).jsonObject.keys,
        )
        assertEquals(setOf("query", "groups", "tests"), Json.parseToJsonElement(MapJson.encode(all)).jsonObject.keys)
    }

    @Test
    fun `exactly six files leave more and moreTests absent`() {
        val world = RelationsWorld()
        val production = (1..6).map { fixture.file(world.symbol(":one", "File$it")) }
        val tests = (1..6).map { fixture.file(world.testSymbol(":two", "Test$it"), SignalKind.TEST_REFERENCE) }
        val answer = TaskAnswer(world.map().explorer).of(taskResult(production).copy(tests = tests))

        assertEquals(6, answer.groups.single().rows.size)
        assertEquals(6, answer.tests.single().rows.size)
        assertEquals(null, answer.more)
        assertEquals(null, answer.moreTests)
        assertEquals(setOf("query", "groups", "tests"), Json.parseToJsonElement(MapJson.encode(answer)).jsonObject.keys)
    }
}
