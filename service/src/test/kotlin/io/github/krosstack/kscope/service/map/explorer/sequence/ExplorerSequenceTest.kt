package io.github.krosstack.kscope.service.map.explorer.sequence

import io.github.krosstack.kscope.diagram.emit.flow.FlowReading
import io.github.krosstack.kscope.diagram.emit.flow.SequenceReading
import io.github.krosstack.kscope.diagram.flow.FlowStepKind
import io.github.krosstack.kscope.service.map.explorer.RelationsWorld
import io.github.krosstack.kscope.service.map.explorer.flow.FlowAnswersFixture
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ExplorerSequenceTest {
    @Test
    fun `sequence maps participant homes messages and outside notes without rebuilding their words`() {
        val fixture = FlowAnswersFixture()
        val map = fixture.world.map()
        val flow = fixture.flow(map)
        val reading = SequenceReading.read(flow)
        val answer = assertNotNull(map.explorerSequence(fixture.node(fixture.root), fixture.root.id.value))

        assertEquals(FlowReading.title(flow, "Sequence"), answer.title)
        assertEquals(reading.notes, answer.notes)
        assertEquals(reading.participants.map { it.label }, answer.participants.map { it.label })
        assertEquals(reading.steps.map { it.text }, answer.steps.map { it.text })
        assertEquals(reading.steps.map { it.kind }, answer.steps.map { it.kind })
        assertEquals(reading.steps.map { it.isDashed }, answer.steps.map { it.isDashed })
        assertEquals(reading.steps.map { it.note }, answer.steps.map { it.note })
        val model = answer.participants.single { it.label == "Model" }
        assertEquals(fixture.model.id.value, model.symbol)
        assertEquals(fixture.node(fixture.model), model.node)
        assertEquals(":app", model.band)
        val callback = answer.steps.single { it.kind == FlowStepKind.PASSES }
        assertEquals(model.key, callback.from)
        assertEquals(model.key, callback.to)
        assertEquals("onSaved", callback.text)
        assertEquals(fixture.callback.id.value, callback.symbol)
        assertEquals(fixture.node(fixture.callback), callback.node)
        val note = answer.steps.single { it.note != null }
        assertEquals("leaves the project: launch, put, close, flush +1", note.note)
        assertEquals(answer.participants.single { it.label == "Store" }.key, note.beside)
    }

    @Test
    fun `types and invalid selections have no sequence`() {
        val fixture = FlowAnswersFixture()
        val map = fixture.world.map()

        assertNull(map.explorerSequence(fixture.node(fixture.model), fixture.model.id.value))
        assertNull(map.explorerSequence(fixture.node(fixture.root)))
        assertNull(map.explorerSequence("missing", fixture.root.id.value))
        assertNull(map.explorerSequence(fixture.node(fixture.root), "missing"))
        assertNull(map.explorerSequence(fixture.node(fixture.state), fixture.root.id.value))
        assertNotNull(map.explorerSequence(fixture.node(fixture.state), fixture.state.id.value))
    }

    @Test
    fun `file participant selects only its file and a call within a file targets itself`() {
        val world = RelationsWorld(listOf(":app"))
        val root = world.symbol(":app", "start")
        val next = world.symbol(":app", "next")
        world.symbols[world.symbols.lastIndex] = next.copy(declaration = root.declaration)
        world.link(root, next)
        val node = "f:repo//app/main/start.kt"
        val answer = assertNotNull(world.map().explorerSequence(node, root.id.value))

        assertEquals(listOf("start.kt"), answer.participants.map { it.label })
        assertEquals(node, answer.participants.single().node)
        assertNull(answer.participants.single().symbol)
        assertEquals("p0", answer.steps.single().from)
        assertEquals("p0", answer.steps.single().to)
        assertEquals("next", answer.steps.single().text)
        assertEquals(next.id.value, answer.steps.single().symbol)
    }

    @Test
    fun `two types with the same name qualify their participants with their bands`() {
        val world = RelationsWorld(listOf(":app", ":one"))
        val first = world.symbol(":app", "Store", "kotlin.class")
        val second = world.symbol(":one", "Store", "kotlin.class")
        val root = world.symbol(":app", "save", owner = first)
        val next = world.symbol(":one", "read", owner = second)
        world.link(root, next)
        val answer = assertNotNull(world.map().explorerSequence("f:repo//app/main/Store.kt", root.id.value))

        assertEquals(listOf("Store (:app)", "Store (:one)"), answer.participants.map { it.label })
        assertTrue(answer.participants.all { it.symbol in setOf(first.id.value, second.id.value) })
    }
}
