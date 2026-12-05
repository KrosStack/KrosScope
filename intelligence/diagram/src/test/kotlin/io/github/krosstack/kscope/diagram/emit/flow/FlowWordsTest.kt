package io.github.krosstack.kscope.diagram.emit.flow

import io.github.krosstack.kscope.diagram.flow.FlowStepKind
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals

internal class FlowWordsTest {
    @Test
    fun `relationship words read from the leading declaration to its target`() {
        val words = mapOf(
            FlowStepKind.CALLS to "calls",
            FlowStepKind.PASSES to "passes on",
            FlowStepKind.IMPLEMENTED to "implemented by",
            FlowStepKind.NATIVE to "implemented natively by",
            FlowStepKind.SERVES to "served by",
            FlowStepKind.LOADS to "loads",
            FlowStepKind.GENERATES to "generates",
            FlowStepKind.FROM to "generated from",
            FlowStepKind.QUERIES to "queries",
            FlowStepKind.READS to "reads",
        )
        assertEquals(FlowStepKind.entries.toSet(), words.keys)
        words.forEach { (kind, word) -> assertEquals(word, FlowWords.of(kind)) }
    }
}
