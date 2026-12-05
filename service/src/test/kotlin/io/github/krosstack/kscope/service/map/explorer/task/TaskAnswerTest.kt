package io.github.krosstack.kscope.service.map.explorer.task

import io.github.krosstack.kscope.retrieval.SignalContribution
import io.github.krosstack.kscope.retrieval.SignalKind
import io.github.krosstack.kscope.service.map.MapJson
import io.github.krosstack.kscope.service.map.explorer.RelationsWorld
import io.github.krosstack.kscope.service.map.explorer.link.RowLimit
import kotlin.test.Test
import kotlin.test.assertEquals

class TaskAnswerTest {
    private val fixture = TaskFixture()

    @Test
    fun `groups now retain engine rank with plain reasons and ranked declarations`() {
        val answer = TaskAnswer(fixture.map.explorer).of(fixture.result())

        assertEquals("follow topic", answer.query)
        assertEquals(listOf(":two", ":one"), answer.groups.map { it.module })
        assertEquals(listOf("First.kt", "Third.kt"), answer.groups.first().rows.map { it.name })
        val first = answer.groups.first().rows.first()
        assertEquals("f:repo//two/main/First.kt", first.node)
        assertEquals(listOf("declaration matches"), first.reasons)
        assertEquals(listOf("run", "First"), first.declarations.map { it.name })
        assertEquals(listOf(fixture.member.id.value, fixture.first.id.value), first.declarations.map { it.symbol })
        assertEquals(listOf(first.node, first.node), first.declarations.map { it.node })
        assertEquals(listOf(":two"), answer.tests.map { it.module })
        assertEquals(listOf("uses matching code"), answer.tests.single().rows.single().reasons)
    }

    @Test
    fun `reasons now use plain words by descending contribution without duplicates`() {
        val ranked = fixture.file(fixture.first).copy(
            reasons = listOf(
                SignalContribution(SignalKind.GRAPH, 0.5),
                SignalContribution(SignalKind.LEXICAL_ARTIFACT, 1.0),
                SignalContribution(SignalKind.GRAPH, 2.0),
            ),
        )
        val answer = TaskAnswer(fixture.map.explorer).of(fixture.result(listOf(ranked)))

        assertEquals(listOf("linked to matches", "file text matches"), answer.groups.single().rows.single().reasons)
    }

    @Test
    fun `a file with five reason kinds shows only the three strongest in score order`() {
        val ranked = fixture.file(fixture.first).copy(
            reasons = listOf(
                SignalContribution(SignalKind.HISTORY, 0.5),
                SignalContribution(SignalKind.GRAPH, 4.0),
                SignalContribution(SignalKind.LEXICAL_ARTIFACT, 2.0),
                SignalContribution(SignalKind.SEMANTIC, 1.0),
                SignalContribution(SignalKind.EXACT, 3.0),
                SignalContribution(SignalKind.GRAPH, 5.0),
            ),
        )
        val builder = TaskAnswer(fixture.map.explorer)
        val result = taskResult(listOf(ranked))

        assertEquals(
            listOf("linked to matches", "exact mention", "file text matches"),
            builder.of(result).groups.single().rows.single().reasons,
        )
        assertEquals(
            listOf("linked to matches", "exact mention", "file text matches"),
            builder.of(result, RowLimit.ALL).groups.single().rows.single().reasons,
        )
    }

    @Test
    fun `ranked rows now show six globally and all shows every row without more`() {
        val world = RelationsWorld()
        val symbols = (1..12).map { world.symbol(":one", "Rank$it") }
        val result = taskResult(symbols.map { fixture.file(it) })
        val builder = TaskAnswer(world.map().explorer)
        val first = builder.of(result)
        val all = builder.of(result, RowLimit.ALL)

        assertEquals((1..6).map { "Rank$it.kt" }, first.groups.single().rows.map { it.name })
        assertEquals("+6 more", first.more)
        assertEquals((1..12).map { "Rank$it.kt" }, all.groups.single().rows.map { it.name })
        assertEquals(null, all.more)
        assertEquals(false, MapJson.encode(all).contains("\"more\""))
    }

    @Test
    fun `no matches gives the exact finding with absent groups and tests`() {
        val answer = TaskAnswer(fixture.map.explorer).of(taskResult(emptyList()))

        assertEquals(emptyList(), answer.groups)
        assertEquals(emptyList(), answer.tests)
        assertEquals("No file of the project matches these words.", answer.finding)
        assertEquals(
            "{\"query\":\"follow topic\",\"finding\":\"No file of the project matches these words.\"}",
            MapJson.encode(answer),
        )
    }

    @Test
    fun `test groups now use the first six test candidates with answer level moreTests`() {
        val world = RelationsWorld()
        val files = (1..12).map {
            world.testSymbol(
                ":one",
                "Check$it",
            )
        }.map { fixture.file(it, SignalKind.TEST_REFERENCE) }
        val result = taskResult(emptyList()).copy(tests = files)
        val builder = TaskAnswer(world.map().explorer)
        val first = builder.of(result)
        val all = builder.of(result, RowLimit.ALL)

        assertEquals(emptyList(), first.groups)
        assertEquals((1..6).map { "Check$it.kt" }, first.tests.single().rows.map { it.name })
        assertEquals("+6 more", first.moreTests)
        assertEquals((1..12).map { "Check$it.kt" }, all.tests.single().rows.map { it.name })
        assertEquals(null, all.moreTests)
        assertEquals(false, MapJson.encode(all).contains("\"more\""))
    }
}
