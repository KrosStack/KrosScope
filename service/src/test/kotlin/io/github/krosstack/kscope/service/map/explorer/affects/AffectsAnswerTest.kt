package io.github.krosstack.kscope.service.map.explorer.affects

import io.github.krosstack.kscope.service.map.explorer.selection.explorerSelection
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class AffectsAnswerTest {
    private val fixture = AffectsFixture()

    @Test
    fun `files aggregate declarations use their surest entry and separate tests by stored role`() {
        val result = fixture.result(
            listOf(
                fixture.entry(fixture.first, 3),
                fixture.entry(fixture.member, 2, "probable"),
                fixture.entry(fixture.second),
                fixture.entry(fixture.test),
            ),
        )
        val answer = assertNotNull(AffectsAnswer(fixture.map.explorer, fixture.selection()).of(result))

        assertEquals("Subject", answer.subject)
        assertEquals(listOf(":two", ":one"), answer.groups.map { it.module })
        val first = answer.groups.last().rows.single()
        assertEquals("f:repo//one/main/First.kt", first.node)
        assertEquals("First.kt", first.name)
        assertEquals(listOf("2 declarations"), first.counts)
        assertEquals("3 steps", first.steps)
        assertEquals(emptyList(), first.tags)
        assertEquals(listOf("1 declaration"), answer.groups.first().rows.single().counts)
        assertEquals("1 step", answer.groups.first().rows.single().steps)
        assertEquals(listOf(":one"), answer.tests.map { it.module })
        assertEquals(listOf("checksSubject.kt"), answer.tests.single().rows.map { it.name })
    }

    @Test
    fun `covering tests now use test source sets and sort after reached tests without steps`() {
        val extra = fixture.world.testSymbol(":two", "ACovering")
        val reached = fixture.result(listOf(fixture.entry(fixture.test, 2)))
        val covering = checkNotNull(extra.declaration).artifact
        val result = reached.copy(tests = reached.tests + covering)
        val answer = assertNotNull(AffectsAnswer(fixture.world.map().explorer, fixture.selection()).of(result))

        assertEquals(emptyList(), answer.groups)
        assertEquals(listOf(":one", ":two"), answer.tests.map { it.module })
        assertEquals(listOf("2 steps", null), answer.tests.flatMap { it.rows }.map { it.steps })
        assertEquals(emptyList(), answer.tests.last().rows.single().tags)
    }

    @Test
    fun `module file and declaration subjects match select and empty findings name their kinds`() {
        val requests = listOf(
            Triple(fixture.node, fixture.subject.id.value, "declaration"),
            Triple(fixture.node, null, "file"),
            Triple("m:repo//:app", null, "module"),
        )

        requests.forEach { (node, symbol, kind) ->
            val selection = assertNotNull(AffectsSelection.of(fixture.map.explorer, node, symbol))
            val answer = assertNotNull(AffectsAnswer(fixture.map.explorer, selection).of(fixture.result()))
            assertEquals(assertNotNull(fixture.map.explorerSelection(node, symbol)).subject.title, answer.subject)
            assertEquals("Nothing else in the project is affected by changing this $kind.", answer.finding)
            assertEquals(emptyList(), answer.groups)
            assertEquals(emptyList(), answer.tests)
        }
    }

    @Test
    fun `unknown mismatched and unsupported selections and roots without an engine answer are refused`() {
        listOf("unknown", "w:", "s:repo//:app@main").forEach { node ->
            assertNull(AffectsSelection.of(fixture.map.explorer, node, null), node)
        }
        assertNull(AffectsSelection.of(fixture.map.explorer, fixture.node, "unknown"))
        assertNull(AffectsSelection.of(fixture.map.explorer, fixture.node, fixture.first.id.value))
        val noRoots = fixture.result().copy(roots = emptyList())
        assertNull(AffectsAnswer(fixture.map.explorer, fixture.selection()).of(noRoots))
    }
}
