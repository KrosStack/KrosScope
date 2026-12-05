package io.github.krosstack.kscope.diagram.emit.flow

import io.github.krosstack.kscope.diagram.flow.FlowOrderStep
import io.github.krosstack.kscope.diagram.flow.FlowStepKind
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

internal class SequenceMermaidTest {
    @Test
    fun `participants follow first appearance and messages can target themselves`() {
        val text = SequenceMermaid.render(FlowFixture.function())
        assertTrue(text.indexOf("as ForYouScreen") < text.indexOf("as ForYouViewModel"))
        assertTrue("p1->>p1: passes on onSaved" !in text)
        assertTrue("p1-->>p1: onSaved" in text)
        assertEquals(1, text.lines().count { "as ForYouViewModel" in it })
    }

    @Test
    fun `duplicate home labels include the band on both participants`() {
        val flow = FlowFixture.function().let { flow ->
            val boxes = flow.boxes.map {
                if (it.key in setOf("b2", "b3")) it.copy(home = "CommonTopics") else it
            }
            flow.copy(boxes = boxes)
        }
        val text = SequenceMermaid.render(flow)
        assertTrue("as CommonTopics (tasktide-api \u203a :server)" in text)
        assertTrue("as CommonTopics (:data)" in text)
        assertEquals(2, text.lines().count { "participant" in it && "as CommonTopics (" in it })
    }

    @Test
    fun `outside steps are notes and implementations use the relationship as the message`() {
        val text = SequenceMermaid.render(FlowFixture.function())
        assertTrue("Note right of p5: leaves the project: launch, put, close, flush +1" in text)
        assertTrue("-->>p3: implemented by" in text)
    }

    @Test
    fun `message kinds and suffixes are retained`() {
        FlowStepKind.entries.forEach { how ->
            val flow = FlowFixture.function().let { flow ->
                flow.copy(
                    boxes = flow.boxes.map { it.copy(suffix = "(String)") },
                    order = listOf(FlowOrderStep("b0", "b1", how, depth = 1)),
                )
            }
            val text = SequenceMermaid.render(flow)
            val expected = when (how) {
                FlowStepKind.IMPLEMENTED -> "-->>p1: implemented by"
                FlowStepKind.CALLS -> "->>p1: setTopics(String)"
                FlowStepKind.PASSES, FlowStepKind.READS -> "-->>p1: setTopics(String)"
                else -> "->>p1: ${FlowWords.of(how)} setTopics(String)"
            }
            assertTrue(expected in text, how.name)
        }
    }

    @Test
    fun `one box still has a participant without messages`() {
        val text = SequenceMermaid.render(FlowFixture.single())
        assertTrue("participant p0 as ForYouViewModel" in text)
        assertTrue("sequenceDiagram" in text)
        assertEquals(0, text.lines().count { "->>" in it })
    }

    @Test
    fun `sequence labels and messages escape syntax and keep complete names`() {
        val flow = FlowFixture.function().let { flow ->
            flow.copy(
                boxes = flow.boxes.map {
                    if (it.key == "b1") it.copy(home = "`Api`", name = "`name with spaces` \"<topic>\"") else it
                },
            )
        }
        val text = SequenceMermaid.render(flow)
        assertTrue("participant p2 as #96;Api#96;" in text)
        assertTrue("#96;name with spaces#96; #34;#60;topic#62;#34;" in text)
    }
}
