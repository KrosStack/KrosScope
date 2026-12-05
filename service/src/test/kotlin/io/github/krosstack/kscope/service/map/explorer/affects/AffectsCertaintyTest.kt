package io.github.krosstack.kscope.service.map.explorer.affects

import io.github.krosstack.kscope.model.NodeRef
import io.github.krosstack.kscope.retrieval.ImpactEntry
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

class AffectsCertaintyTest {
    private val fixture = AffectsFixture()
    private val module = NodeRef.OfModule(fixture.world.modules.getValue(":one").id)
    private val sourceSet = NodeRef.OfSourceSet(fixture.world.main.getValue(":one").id)

    @Test
    fun `a certain file entry at three steps wins over a heuristic entry at one step`() {
        val row = row(
            listOf(fixture.entry(fixture.first, 3), fixture.entry(fixture.member, 1, "heuristic")),
        )

        assertEquals("3 steps", row.steps)
        assertEquals(emptyList(), row.tags)
    }

    @Test
    fun `a probable file entry wins over an equally near heuristic entry`() {
        val row = row(
            listOf(fixture.entry(fixture.first, 2, "heuristic"), fixture.entry(fixture.member, 2, "probable")),
        )

        assertEquals("2 steps", row.steps)
        assertEquals(listOf("probable"), row.tags.map { it.tag })
    }

    @Test
    fun `equally certain file entries use the nearer distance`() {
        val row = row(listOf(fixture.entry(fixture.first, 4), fixture.entry(fixture.member, 1)))

        assertEquals("1 step", row.steps)
        assertEquals(emptyList(), row.tags)
    }

    @Test
    fun `a certain group entry at three steps wins over a heuristic entry at one step`() {
        val entries = listOf(
            ImpactEntry(module, 3, "exact", emptyList()),
            ImpactEntry(sourceSet, 1, "heuristic", emptyList()),
        )
        val group = answer(entries).groups.single()

        assertEquals("3 steps", group.steps)
        assertEquals(emptyList(), group.tags)
    }

    @Test
    fun `a probable group entry wins over an equally near heuristic entry`() {
        val entries = listOf(
            ImpactEntry(module, 2, "heuristic", emptyList()),
            ImpactEntry(sourceSet, 2, "probable", emptyList()),
        )
        val group = answer(entries).groups.single()

        assertEquals("2 steps", group.steps)
        assertEquals(listOf("probable"), group.tags.map { it.tag })
    }

    @Test
    fun `equally certain group entries use the nearer distance`() {
        val entries = listOf(
            ImpactEntry(module, 4, "exact", emptyList()),
            ImpactEntry(sourceSet, 1, "exact", emptyList()),
        )
        val group = answer(entries).groups.single()

        assertEquals("1 step", group.steps)
        assertEquals(emptyList(), group.tags)
    }

    private fun row(entries: List<ImpactEntry>): AffectsRow = answer(entries).groups.single().rows.single()

    private fun answer(entries: List<ImpactEntry>): ExplorerAffects = assertNotNull(
        AffectsAnswer(fixture.map.explorer, fixture.selection()).of(fixture.result(entries)),
    )
}
