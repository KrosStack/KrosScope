package io.github.krosstack.kscope.service.map.explorer.affects

import io.github.krosstack.kscope.model.NodeRef
import io.github.krosstack.kscope.retrieval.TaskRetrieval
import io.github.krosstack.kscope.service.map.explorer.RelationsWorld
import io.github.krosstack.kscope.service.map.explorer.SnapshotGraph
import io.github.krosstack.kscope.service.map.notAnalysedFrom
import io.github.krosstack.kscope.service.map.unresolvedFrom
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

class IncompleteImpactTest {
    @Test
    fun `an unresolved relationship prevents a no impact conclusion`() {
        val world = RelationsWorld()
        val subject = world.symbol(":app", "Subject")
        world.links += unresolvedFrom(NodeRef.OfSymbol(subject.id))

        assertIncomplete(world)
    }

    @Test
    fun `an unanalysed boundary prevents a no impact conclusion`() {
        val world = RelationsWorld()
        val subject = world.symbol(":app", "Subject")
        world.links += notAnalysedFrom(NodeRef.OfSymbol(subject.id))

        assertIncomplete(world)
    }

    @Test
    fun `resolved affected files do not hide incomplete analysis`() {
        val world = RelationsWorld()
        val subject = world.symbol(":app", "Subject")
        val dependent = world.symbol(":one", "Dependent")
        world.link(dependent, subject)
        world.links += notAnalysedFrom(NodeRef.OfSymbol(subject.id))
        val index = world.map().explorer
        val selection = assertNotNull(AffectsSelection.of(index, "f:repo//app/main/Subject.kt", null))
        val result = TaskRetrieval(SnapshotGraph(index), ImpactSearch).impact(selection.text)

        val answer = assertNotNull(AffectsAnswer(index, selection).of(result))

        assertEquals(listOf(":one"), answer.groups.map { it.module })
        assertEquals(
            "Impact is incomplete because some relationships are unresolved or not analysed.",
            answer.finding,
        )
    }

    private fun assertIncomplete(world: RelationsWorld) {
        val index = world.map().explorer
        val selection = assertNotNull(AffectsSelection.of(index, "f:repo//app/main/Subject.kt", null))
        val result = TaskRetrieval(SnapshotGraph(index), ImpactSearch).impact(selection.text)
        assertEquals(1, result.unresolved.size)
        assertEquals(emptyList(), result.affected)

        val answer = assertNotNull(AffectsAnswer(index, selection).of(result))

        assertEquals(emptyList(), answer.groups)
        assertEquals(emptyList(), answer.tests)
        assertEquals(
            "Impact is incomplete because some relationships are unresolved or not analysed.",
            answer.finding,
        )
    }
}
