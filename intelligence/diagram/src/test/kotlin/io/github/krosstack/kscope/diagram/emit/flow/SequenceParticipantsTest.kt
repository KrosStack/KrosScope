package io.github.krosstack.kscope.diagram.emit.flow

import io.github.krosstack.kscope.diagram.flow.FlowHomeKind
import org.junit.jupiter.api.Test
import kotlin.test.assertTrue

internal class SequenceParticipantsTest {
    @Test
    fun `a file holding one flow declaration uses the full function name`() {
        val flow = FlowFixture.function().let {
            it.copy(
                boxes = it.boxes.map { box ->
                    if (box.key == "b5") {
                        box.copy(
                            home = "Screen.kt",
                            homeKey = "sample//src/Screen.kt",
                            homeKind = FlowHomeKind.FILE,
                            suffix = "(Topic)",
                        )
                    } else {
                        box
                    }
                },
            )
        }
        val text = SequenceMermaid.render(flow)
        assertTrue("participant p0 as ForYouScreen(Topic)\n" in text)
        assertTrue("p0->>p1: updateTopicSelection\n" in text)
    }

    @Test
    fun `a file holding several declarations keeps its file name`() {
        val flow = FlowFixture.function().let {
            it.copy(
                boxes = it.boxes.map { box ->
                    if (box.key in setOf("b0", "b4")) {
                        box.copy(home = "Actions.kt", homeKey = "sample//src/Actions.kt", homeKind = FlowHomeKind.FILE)
                    } else {
                        box
                    }
                },
            )
        }
        val text = SequenceMermaid.render(flow)
        assertTrue("participant p1 as Actions.kt\n" in text)
        assertTrue("p1-->>p1: onSaved\n" in text)
    }

    @Test
    fun `renamed participants still disambiguate matching labels by band`() {
        val flow = FlowFixture.function().let {
            it.copy(
                boxes = it.boxes.map { box ->
                    if (box.key in setOf("b2", "b3")) {
                        box.copy(home = "Actions.kt", homeKey = "sample//src/Actions.kt", homeKind = FlowHomeKind.FILE)
                    } else {
                        box
                    }
                },
            )
        }
        val text = SequenceMermaid.render(flow)
        assertTrue("as setTopics (tasktide-api \u203a :server)" in text)
        assertTrue("as setTopics (:data)" in text)
    }

    @Test
    fun `sequence title and key name what is drawn`() {
        val text = SequenceMermaid.render(FlowFixture.function())
        assertTrue("title: \"Sequence of " in text)
        assertTrue("%% key: dashed message = passes on, implemented by\n" in text)
    }

    @Test
    fun `file homes use the function name regardless of extension`() {
        val original = FlowFixture.single()
        val boxes = original.boxes.map {
            it.copy(home = "Actions.source", homeKey = "sample//src/Actions.source", homeKind = FlowHomeKind.FILE)
        }
        val flow = original.copy(boxes = boxes)
        assertTrue("participant p0 as updateTopicSelection\n" in SequenceMermaid.render(flow))
    }

    @Test
    fun `a type name ending in a source extension remains a type label`() {
        val original = FlowFixture.single()
        val flow = original.copy(boxes = original.boxes.map { it.copy(home = "Actions.kt") })
        assertTrue("participant p0 as Actions.kt\n" in SequenceMermaid.render(flow))
    }
}
