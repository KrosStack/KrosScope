package io.github.krosstack.kscope.service.map.explorer.affects

import io.github.krosstack.kscope.model.NodeRef
import io.github.krosstack.kscope.model.RelationKind
import io.github.krosstack.kscope.model.Relationship
import io.github.krosstack.kscope.retrieval.ImpactEntry
import io.github.krosstack.kscope.service.map.edge
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/** Checks container placement when the engine starts at a declaration or file. */
class AffectsPathTest {
    private val fixture = AffectsFixture()
    private val module = NodeRef.OfModule(fixture.world.modules.getValue(":one").id)
    private val root = NodeRef.OfModule(fixture.world.modules.getValue(":app").id)

    /** Keeps the engine distance for a production path from a declaration. */
    @Test
    fun `a declaration reaches a production module at the engine distance`() {
        val link = dependency("implementation")
        val answer = answer(module, listOf(link))

        assertEquals(":one", answer.groups.single().module)
        assertEquals("3 steps", answer.groups.single().steps)
        assertEquals(emptyList(), answer.groups.single().rows)
        assertEquals(emptyList(), answer.tests)
    }

    /** Recognizes a dependency used exclusively by tests. */
    @Test
    fun `a declaration reaches a module through a test only dependency`() {
        val link = dependency("testImplementation")
        val answer = answer(module, listOf(link))

        assertEquals(emptyList(), answer.groups)
        assertEquals(":one", answer.tests.single().module)
        assertEquals("3 steps", answer.tests.single().steps)
        assertEquals(emptyList(), answer.tests.single().rows)
    }

    /** Judges a path step by all links between its endpoints. */
    @Test
    fun `a production link between the same ends prevents a test only step`() {
        val link = dependency("testImplementation")
        dependency("implementation")
        val answer = answer(module, listOf(link))

        assertEquals(":one", answer.groups.single().module)
        assertEquals("3 steps", answer.groups.single().steps)
        assertEquals(emptyList(), answer.tests)
    }

    /** Classifies test source sets independently of dependency steps. */
    @Test
    fun `a test source set stays under tests without a test only step`() {
        val sourceSet = NodeRef.OfSourceSet(fixture.world.tests.getValue(":one").id)
        val answer = answer(sourceSet, emptyList())

        assertEquals(emptyList(), answer.groups)
        assertEquals(":one", answer.tests.single().module)
        assertEquals("3 steps", answer.tests.single().steps)
    }

    /** Applies the same fallback to a selected file. */
    @Test
    fun `a file root also uses the path rule`() {
        val result = fixture.result(listOf(ImpactEntry(module, 4, "exact", emptyList()))).copy(
            roots = listOf(NodeRef.OfArtifact(checkNotNull(fixture.subject.declaration).artifact)),
        )
        val answer = assertNotNull(AffectsAnswer(fixture.map.explorer, fixture.selection(null)).of(result))

        assertEquals(":one", answer.groups.single().module)
        assertEquals("4 steps", answer.groups.single().steps)
        assertEquals(emptyList(), answer.tests)
    }

    private fun dependency(configuration: String): Relationship = edge(module, root, RelationKind.DEPENDS_ON).copy(
        attributes = mapOf("configuration" to configuration),
    ).also { fixture.world.links += it }

    private fun answer(node: NodeRef, path: List<Relationship>): ExplorerAffects {
        val result = fixture.result(listOf(ImpactEntry(node, 3, "exact", path)))
        return assertNotNull(AffectsAnswer(fixture.world.map().explorer, fixture.selection()).of(result))
    }
}
