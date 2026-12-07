package io.github.krosstack.kscope.diagram.emit.flow

import io.github.krosstack.kscope.diagram.flow.FlowHomeKind
import io.github.krosstack.kscope.diagram.flow.FlowOrderStep
import io.github.krosstack.kscope.diagram.flow.FlowStepKind
import io.github.krosstack.kscope.diagram.flow.sequence.FlowSequence
import io.github.krosstack.kscope.diagram.flow.sequence.SequenceStep
import kotlinx.serialization.json.Json
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

internal class SequenceReadingTest {
    @Test
    fun `golden sequence retains first appearance homes steps and the note position`() {
        val flow = FlowFixture.function()
        val sequence = SequenceReading.read(flow)

        assertEquals(FlowReading.title(flow, "Sequence"), sequence.title)
        assertEquals(
            listOf("ForYouScreen", "ForYouViewModel", "Topics", "RemoteTopics", "LocalTopics", "TopicsDatabase"),
            sequence.participants.map { it.label },
        )
        assertEquals((0..5).map { "p$it" }, sequence.participants.map { it.key })
        assertEquals(flow.boxes[0].homeKey, sequence.participants[1].homeKey)
        assertEquals(FlowHomeKind.TYPE, sequence.participants[1].homeKind)
        assertEquals(1, sequence.participants[2].band)
        assertEquals(listOf("p0", "p1", "p2", "p2", "p4", null, "p1"), sequence.steps.map { it.from })
        assertEquals(listOf("p1", "p2", "p3", "p4", "p5", null, "p1"), sequence.steps.map { it.to })
        assertEquals("implemented by", sequence.steps[2].text)
        assertEquals(FlowStepKind.IMPLEMENTED, sequence.steps[2].kind)
        assertTrue(sequence.steps[2].isDashed)
        assertEquals("b2", sequence.steps[2].box)
        assertEquals("leaves the project: launch, put, close, flush +1", sequence.steps[5].note)
        assertEquals("p5", sequence.steps[5].beside)
        assertEquals("onSaved", sequence.steps.last().text)
        assertEquals(FlowReading.counts(flow), sequence.notes)
        val encoded = Json.encodeToString(FlowSequence.serializer(), sequence)
        assertEquals(sequence, Json.decodeFromString(FlowSequence.serializer(), encoded))
    }

    @Test
    fun `golden sequence retains every message and the outside note between the messages`() {
        val sequence = SequenceReading.read(FlowFixture.function())

        assertEquals(
            listOf(
                SequenceStep("p0", "p1", "updateTopicSelection", FlowStepKind.CALLS, box = "b0"),
                SequenceStep("p1", "p2", "setTopics", FlowStepKind.CALLS, box = "b1"),
                SequenceStep("p2", "p3", "implemented by", FlowStepKind.IMPLEMENTED, isDashed = true, box = "b2"),
                SequenceStep("p2", "p4", "implemented by", FlowStepKind.IMPLEMENTED, isDashed = true, box = "b3"),
                SequenceStep("p4", "p5", "write", FlowStepKind.CALLS, box = "b6"),
                SequenceStep(note = "leaves the project: launch, put, close, flush +1", beside = "p5"),
                SequenceStep("p1", "p1", "onSaved", FlowStepKind.PASSES, isDashed = true, box = "b4"),
            ),
            sequence.steps,
        )
    }

    @Test
    fun `equal participant names keep the existing band qualification rule`() {
        val flow = FlowFixture.function().let {
            it.copy(
                boxes = it.boxes.map { box ->
                    if (box.key in setOf("b2", "b3")) box.copy(home = "CommonTopics") else box
                },
            )
        }

        assertEquals(
            listOf("CommonTopics (tasktide-api \u203a :server)", "CommonTopics (:data)"),
            SequenceReading.read(flow).participants.filter { it.label.startsWith("CommonTopics") }.map { it.label },
        )
    }

    @Test
    fun `an isolated box still supplies its home as the only participant`() {
        val sequence = SequenceReading.read(FlowFixture.single())

        assertEquals(listOf("p0"), sequence.participants.map { it.key })
        assertEquals(listOf("ForYouViewModel"), sequence.participants.map { it.label })
        assertEquals(emptyList(), sequence.steps)
        assertEquals(emptyList(), sequence.notes)
    }

    @Test
    fun `sequence note defaults stay absent even when an encoder requests defaults`() {
        val note = SequenceStep(note = "leaves the project: launch", beside = "p0")
        val json = Json { encodeDefaults = true }

        assertEquals(
            "{\"note\":\"leaves the project: launch\",\"beside\":\"p0\"}",
            json.encodeToString(SequenceStep.serializer(), note),
        )
    }

    @Test
    fun `every message kind retains its exact words suffix and line style`() {
        val messages = mapOf(
            FlowStepKind.CALLS to "setTopics(String)",
            FlowStepKind.PASSES to "setTopics(String)",
            FlowStepKind.READS to "setTopics(String)",
            FlowStepKind.IMPLEMENTED to "implemented by",
            FlowStepKind.NATIVE to "implemented natively by setTopics(String)",
            FlowStepKind.SERVES to "served by setTopics(String)",
            FlowStepKind.LOADS to "loads setTopics(String)",
            FlowStepKind.GENERATES to "generates setTopics(String)",
            FlowStepKind.FROM to "generated from setTopics(String)",
            FlowStepKind.QUERIES to "queries setTopics(String)",
        )
        val dashed = setOf(FlowStepKind.PASSES, FlowStepKind.READS, FlowStepKind.IMPLEMENTED)
        messages.forEach { (kind, text) ->
            val flow = FlowFixture.function().let {
                it.copy(
                    boxes = it.boxes.map { box -> box.copy(suffix = "(String)") },
                    order = listOf(FlowOrderStep("b0", "b1", kind, depth = 1)),
                )
            }
            assertEquals(
                SequenceStep("p0", "p1", text, kind, isDashed = kind in dashed, box = "b1"),
                SequenceReading.read(flow).steps.single(),
            )
        }
    }
}
