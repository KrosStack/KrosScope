package io.github.krosstack.kscope.service.map.explorer.affects

import io.github.krosstack.kscope.model.EvidenceClass
import io.github.krosstack.kscope.model.NodeRef
import io.github.krosstack.kscope.model.RelationKind
import io.github.krosstack.kscope.model.Relationship
import io.github.krosstack.kscope.model.Scope
import io.github.krosstack.kscope.retrieval.ChangeScope
import io.github.krosstack.kscope.retrieval.ImpactEntry
import io.github.krosstack.kscope.retrieval.ImpactResult
import io.github.krosstack.kscope.retrieval.TaskRetrieval
import io.github.krosstack.kscope.service.map.edge
import io.github.krosstack.kscope.service.map.explorer.RelationsWorld
import io.github.krosstack.kscope.service.map.explorer.SnapshotGraph
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/** Exercises build-model dependency provenance through the impact walk and the affects answer. */
class AffectsDependencyTest {
    private val world = RelationsWorld()

    @Test
    fun `a test configuration module dependency belongs only to tests`() {
        world.links += dependency(":one", ":app", "testImplementation")
        val answer = answer()

        assertEquals(emptyList(), answer.groups)
        assertEquals(listOf(":one"), answer.tests.map { it.module })
        assertEquals("m:repo//:one", answer.tests.single().node)
        assertEquals("1 step", answer.tests.single().steps)
        assertEquals(emptyList(), answer.tests.single().rows)
    }

    @Test
    fun `a module dependency scoped to a test source set belongs only to tests`() {
        world.links += dependency(":one", ":app", "testImplementation").copy(
            scope = Scope(sourceSet = world.tests.getValue(":one").id),
        )
        val answer = answer()

        assertEquals(emptyList(), answer.groups)
        assertEquals(listOf(":one"), answer.tests.map { it.module })
        assertEquals("1 step", answer.tests.single().steps)
        assertEquals(emptyList(), answer.tests.single().rows)
    }

    /** The impact engine retains the first link that reaches a node. */
    @Test
    fun `a production dependency recorded before a test dependency belongs to groups`() {
        assertProductionOrder(listOf("implementation", "testImplementation"))
    }

    /** A later production link must override the first recorded link's test provenance. */
    @Test
    fun `a test dependency recorded before a production dependency belongs to groups`() {
        assertProductionOrder(listOf("testImplementation", "implementation"))
    }

    /** The restricting dependency may appear earlier than the final step in the impact path. */
    @Test
    fun `a production step after a test only step still belongs to tests`() {
        world.links += dependency(":one", ":app", "testImplementation")
        world.links += dependency(":two", ":one", "implementation")
        val answer = answer()

        assertEquals(emptyList(), answer.groups)
        assertEquals(listOf(":one", ":two"), answer.tests.map { it.module })
        assertEquals(listOf("1 step", "2 steps"), answer.tests.map { it.steps })
        assertEquals(listOf(emptyList(), emptyList()), answer.tests.map { it.rows })
    }

    /** Source-set roles remain authoritative independently of module configuration attributes. */
    @Test
    fun `a test source set dependency still belongs to tests`() {
        world.links += dependency(":one", ":app", "implementation").copy(
            from = NodeRef.OfSourceSet(world.tests.getValue(":one").id),
        )
        val answer = answer()

        assertEquals(emptyList(), answer.groups)
        assertEquals(listOf(":one"), answer.tests.map { it.module })
        assertEquals("1 step", answer.tests.single().steps)
        assertEquals(emptyList(), answer.tests.single().rows)
    }

    /** An engine path alone cannot establish production reachability in the snapshot. */
    @Test
    fun `a dependency step without a stored link belongs to tests`() {
        val app = NodeRef.OfModule(world.modules.getValue(":app").id)
        val one = NodeRef.OfModule(world.modules.getValue(":one").id)
        val step = edge(one, app, RelationKind.DEPENDS_ON)
        val result = ImpactResult(
            requested = app.id.value,
            roots = listOf(app),
            affected = listOf(ImpactEntry(one, 1, "exact", listOf(step))),
            scope = ChangeScope(emptyList(), emptyList(), emptyList(), emptyList(), emptyList(), false),
            tests = emptyList(),
            unresolved = emptyList(),
        )
        val index = world.map().explorer
        val selection = assertNotNull(AffectsSelection.of(index, "m:repo//:app", null))
        val answer = assertNotNull(AffectsAnswer(index, selection).of(result))

        assertEquals(emptyList(), index.snapshotLinks.outgoing(one).toList())
        assertEquals(emptyList(), answer.groups)
        assertEquals(listOf(":one"), answer.tests.map { it.module })
        assertEquals("1 step", answer.tests.single().steps)
    }

    /** Dependency provenance is aggregated per pair of endpoints, rather than per source module. */
    @Test
    fun `a production dependency on another target does not change a test only step`() {
        world.links += dependency(":one", ":app", "testImplementation")
        world.links += dependency(":one", ":two", "implementation")
        val answer = answer()

        assertEquals(emptyList(), answer.groups)
        assertEquals(listOf(":one"), answer.tests.map { it.module })
        assertEquals("1 step", answer.tests.single().steps)
    }

    private fun assertProductionOrder(configurations: List<String>) {
        configurations.forEach { world.links += dependency(":one", ":app", it) }
        val answer = answer()

        assertEquals(listOf(":one"), answer.groups.map { it.module })
        assertEquals("m:repo//:one", answer.groups.single().node)
        assertEquals("1 step", answer.groups.single().steps)
        assertEquals(emptyList(), answer.groups.single().rows)
        assertEquals(emptyList(), answer.tests)
    }

    private fun dependency(from: String, to: String, configuration: String): Relationship = edge(
        NodeRef.OfModule(world.modules.getValue(from).id),
        NodeRef.OfModule(world.modules.getValue(to).id),
        RelationKind.DEPENDS_ON,
    ).copy(evidenceClass = EvidenceClass.BUILD_MODEL, attributes = mapOf("configuration" to configuration))

    private fun answer(): ExplorerAffects {
        val index = world.map().explorer
        val selection = assertNotNull(AffectsSelection.of(index, "m:repo//:app", null))
        val result = TaskRetrieval(SnapshotGraph(index), ImpactSearch).impact(selection.text)
        return assertNotNull(AffectsAnswer(index, selection).of(result))
    }
}
