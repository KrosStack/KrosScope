package io.github.krosstack.kscope.service.map.explorer.affects

import io.github.krosstack.kscope.model.NodeRef
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

class AffectsSelectedTestsTest {
    private val fixture = AffectsFixture()
    private val ref = checkNotNull(fixture.test.declaration).artifact
    private val node = "f:repo//one/checks/checksSubject.kt"

    @Test
    fun `a selected test file is not its own covering test and leaves a finding`() {
        assertEmpty(NodeRef.OfArtifact(ref), null, "file")
    }

    @Test
    fun `a selected declaration in a test file is not its own covering test and leaves a finding`() {
        assertEmpty(NodeRef.OfSymbol(fixture.test.id), fixture.test.id.value, "declaration")
    }

    @Test
    fun `a selected module excludes its own covering files unless an entry reached them`() {
        val root = NodeRef.OfModule(fixture.world.modules.getValue(":one").id)
        val selection = assertNotNull(AffectsSelection.of(fixture.map.explorer, "m:repo//:one", null))
        val result = fixture.result().copy(roots = listOf(root), tests = listOf(ref))
        val builder = AffectsAnswer(fixture.map.explorer, selection)
        val empty = assertNotNull(builder.of(result))
        val reached = assertNotNull(builder.of(result.copy(affected = listOf(fixture.entry(fixture.test)))))

        assertEquals(emptyList(), empty.tests)
        assertEquals("Nothing else in the project is affected by changing this module.", empty.finding)
        assertEquals(listOf("checksSubject.kt"), reached.tests.single().rows.map { it.name })
        assertEquals("1 step", reached.tests.single().rows.single().steps)
    }

    private fun assertEmpty(root: NodeRef, symbol: String?, kind: String) {
        val selection = assertNotNull(AffectsSelection.of(fixture.map.explorer, node, symbol))
        val result = fixture.result().copy(roots = listOf(root), tests = listOf(ref))
        val answer = assertNotNull(AffectsAnswer(fixture.map.explorer, selection).of(result))

        assertEquals(emptyList(), answer.groups)
        assertEquals(emptyList(), answer.tests)
        assertEquals("Nothing else in the project is affected by changing this $kind.", answer.finding)
    }
}
