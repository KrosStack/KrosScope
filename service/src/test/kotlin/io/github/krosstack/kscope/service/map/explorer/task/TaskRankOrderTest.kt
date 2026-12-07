package io.github.krosstack.kscope.service.map.explorer.task

import io.github.krosstack.kscope.retrieval.SignalContribution
import io.github.krosstack.kscope.retrieval.SignalKind
import io.github.krosstack.kscope.service.map.explorer.RelationsWorld
import kotlin.test.Test
import kotlin.test.assertEquals

class TaskRankOrderTest {
    @Test
    fun `ranked tests now precede covering candidates even when their names sort later`() {
        val world = RelationsWorld()
        val z = world.testSymbol(":two", "ZTest")
        val a = world.testSymbol(":one", "ATest")
        val fixture = TaskFixture()
        val result = taskResult(listOf(fixture.file(z), fixture.file(a))).copy(
            tests = listOf(fixture.file(a, SignalKind.TEST_REFERENCE), fixture.file(z, SignalKind.TEST_REFERENCE)),
        )
        val answer = TaskAnswer(world.map().explorer).of(result)

        assertEquals(listOf(":two", ":one"), answer.tests.map { it.module })
        assertEquals(listOf("ZTest.kt", "ATest.kt"), answer.tests.flatMap { it.rows }.map { it.name })
    }

    @Test
    fun `merged test reasons now keep the strongest contribution from both lists without duplicates`() {
        val fixture = TaskFixture()
        val ranked = fixture.file(fixture.test).copy(
            reasons = listOf(SignalContribution(SignalKind.GRAPH, 2.0)),
        )
        val covering = ranked.copy(
            reasons = listOf(
                SignalContribution(SignalKind.TEST_RELATION, 0.5),
                SignalContribution(SignalKind.TEST_REFERENCE, 3.0),
            ),
        )
        val result = taskResult(listOf(ranked)).copy(tests = listOf(covering))
        val answer = TaskAnswer(fixture.map.explorer).of(result)

        assertEquals(
            listOf("uses matching code", "linked to matches", "tests matching code"),
            answer.tests.single().rows.single().reasons,
        )
        assertEquals(1, answer.tests.single().rows.size)
    }
}
