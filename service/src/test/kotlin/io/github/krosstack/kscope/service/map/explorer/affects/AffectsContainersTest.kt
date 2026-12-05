package io.github.krosstack.kscope.service.map.explorer.affects

import io.github.krosstack.kscope.model.EvidenceClass
import io.github.krosstack.kscope.model.NodeRef
import io.github.krosstack.kscope.model.RelationKind
import io.github.krosstack.kscope.retrieval.ImpactEntry
import io.github.krosstack.kscope.service.map.MapJson
import io.github.krosstack.kscope.service.map.edge
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class AffectsContainersTest {
    private val fixture = AffectsFixture()
    private val root = NodeRef.OfModule(fixture.world.modules.getValue(":app").id)

    @Test
    fun `a build dependency reaches a module group with steps and no file rows`() {
        val node = NodeRef.OfModule(fixture.world.modules.getValue(":one").id)
        val answer = answer(listOf(dependency(node)))
        val group = answer.groups.single()

        assertEquals(":one", group.module)
        assertEquals("m:repo//:one", group.node)
        assertEquals("1 step", group.steps)
        assertEquals(emptyList(), group.rows)
        assertEquals(emptyList(), group.tags)
        assertEquals(null, group.more)
        assertEquals(emptyList(), answer.tests)
        assertNull(answer.finding)
        assertEquals(
            "{\"subject\":\":app\",\"groups\":[{\"module\":\":one\",\"rows\":[]," +
                "\"node\":\"m:repo//:one\",\"steps\":\"1 step\"}]}",
            MapJson.encode(answer),
        )
    }

    @Test
    fun `only a test source set build dependency makes a test group without rows`() {
        val node = NodeRef.OfSourceSet(fixture.world.tests.getValue(":one").id)
        val answer = answer(listOf(dependency(node)))

        assertEquals(emptyList(), answer.groups)
        assertEquals(":one", answer.tests.single().module)
        assertEquals("m:repo//:one", answer.tests.single().node)
        assertEquals("1 step", answer.tests.single().steps)
        assertEquals(emptyList(), answer.tests.single().rows)
        assertNull(answer.finding)
    }

    @Test
    fun `a group heading uses its production certainty and distance`() {
        val module = NodeRef.OfModule(fixture.world.modules.getValue(":one").id)
        val main = NodeRef.OfSourceSet(fixture.world.main.getValue(":one").id)
        val answer = answer(
            listOf(
                dependency(module).copy(distance = 3, certainty = "heuristic"),
                dependency(main).copy(distance = 2, certainty = "probable"),
                fixture.entry(fixture.first),
            ),
        )
        val group = answer.groups.single()

        assertEquals("1 step", group.steps)
        assertEquals(emptyList(), group.tags)
        assertEquals(listOf("First.kt"), group.rows.map { it.name })
        assertEquals("1 step", group.rows.single().steps)
        assertEquals("file", group.rows.single().icon)
        assertEquals(emptyList(), group.rows.single().tags)
    }

    @Test
    fun `groups order by production distance rather than the engine distance`() {
        val module = NodeRef.OfModule(fixture.world.modules.getValue(":one").id)
        val answer = answer(listOf(dependency(module), fixture.entry(fixture.second, 2)))
        val reverse = answer(listOf(dependency(module).copy(distance = 3), fixture.entry(fixture.second, 2)))
        val tied = answer(listOf(dependency(module).copy(distance = 2), fixture.entry(fixture.second, 2)))
        val headings = listOf(answer, reverse, tied).map { it.groups.first().steps }

        assertEquals(listOf(":one", ":two"), answer.groups.map { it.module })
        assertEquals(listOf(":one", ":two"), reverse.groups.map { it.module })
        assertEquals(listOf(":one", ":two"), tied.groups.map { it.module })
        assertEquals(listOf("1 step", "1 step", "1 step"), headings)
    }

    private fun dependency(node: NodeRef): ImpactEntry {
        val link = edge(node, root, RelationKind.DEPENDS_ON).copy(
            evidenceClass = EvidenceClass.BUILD_MODEL,
            attributes = mapOf("configuration" to "implementation"),
        )
        fixture.world.links += link
        return ImpactEntry(node, 1, "exact", listOf(link))
    }

    private fun answer(entries: List<ImpactEntry>): ExplorerAffects {
        val index = fixture.world.map().explorer
        val selection = assertNotNull(AffectsSelection.of(index, "m:repo//:app", null))
        val result = fixture.result(entries).copy(requested = root.id.value, roots = listOf(root))
        return assertNotNull(AffectsAnswer(index, selection).of(result))
    }
}
