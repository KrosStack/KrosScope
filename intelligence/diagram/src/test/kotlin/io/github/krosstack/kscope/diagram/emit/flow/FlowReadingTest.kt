package io.github.krosstack.kscope.diagram.emit.flow

import io.github.krosstack.kscope.diagram.flow.Flow
import io.github.krosstack.kscope.diagram.flow.FlowCounts
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

internal class FlowReadingTest {
    @Test
    fun `reading supplies the golden title band names calls and outside label`() {
        val flow = FlowFixture.function()

        assertEquals(
            "Flow of ForYouViewModel.updateTopicSelection: 7 boxes, 7 calls not drawn, 3 starters not drawn",
            FlowReading.title(flow),
        )
        assertEquals("tasktide-api \u203a :server", FlowReading.band(flow.bands[1]))
        assertEquals("setTopics(String)", FlowReading.name(flow.boxes[1].copy(suffix = "(String)")))
        assertEquals("+7 calls", FlowReading.more(flow.boxes[3]))
        assertNull(FlowReading.more(flow.boxes[0]))
        assertNull(FlowReading.doubles(flow.boxes[0]))
        val names = flow.boxes.last().outside
        assertEquals("launch, put, close, flush", FlowReading.outside(names.take(4)))
        assertEquals("launch, put, close, flush +1", FlowReading.outside(names))
    }

    @Test
    fun `reading counts every omission in singular and plural without keys or comment markers`() {
        val endings = listOf(
            listOf("call", "test that starts it", "starter", "implementation", "property", "member function"),
            listOf("calls", "tests that start it", "starters", "implementations", "properties", "member functions"),
        )
        endings.forEachIndexed { index, words ->
            val count = index + 1
            val flow = countedFlow(count)
            assertEquals(
                countedSentences(count, words),
                FlowReading.counts(flow),
            )
            assertEquals("+$count ${words[0]}", FlowReading.more(flow.boxes.single()))
            assertEquals("$count ${words[3]} in test-support modules", FlowReading.doubles(flow.boxes.single()))
        }
    }

    private fun countedFlow(count: Int): Flow = FlowFixture.single().let {
        it.copy(
            boxes = it.boxes.map { box -> box.copy(moreCalls = count, testDoubles = count) },
            counts = FlowCounts(
                boxes = 1,
                testStarters = count,
                moreStarters = count,
                stateNotDrawn = count,
                stateNotSearched = count,
                members = count,
                isCutByReadLimit = true,
            ),
        )
    }

    private fun countedSentences(count: Int, words: List<String>): List<String> = listOf(
        "$count ${words[0]} not drawn",
        "$count ${words[1]}",
        "$count ${words[2]} not drawn",
        "ForYouViewModel.updateTopicSelection: $count ${words[3]} in test-support modules",
        "$count ${words[4]} of the state not drawn",
        "$count ${words[4]} of the state not searched",
        "$count ${words[5]} not walked",
        "the read limit ended the walk",
    )
}
