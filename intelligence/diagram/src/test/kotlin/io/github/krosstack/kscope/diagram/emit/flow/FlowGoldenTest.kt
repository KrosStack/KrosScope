package io.github.krosstack.kscope.diagram.emit.flow

import org.junit.jupiter.api.Test
import kotlin.test.assertEquals

internal class FlowGoldenTest {
    @Test
    fun `the declaration flow matches Mermaid DOT JSON and sequence goldens`() {
        val flow = FlowFixture.function()
        repeat(3) {
            assertGolden("flow-function.mmd", FlowMermaid.render(flow))
            assertGolden("flow-function.dot", FlowDot.render(flow))
            assertGolden("flow-function.json", FlowJson.render(flow))
            assertGolden("sequence-function.mmd", SequenceMermaid.render(flow))
        }
    }

    @Test
    fun `the type flow matches its golden`() {
        assertGolden("flow-type.mmd", FlowMermaid.render(FlowFixture.type()))
    }

    @Test
    fun `the returned state matches its golden`() {
        assertGolden("flow-state.mmd", FlowMermaid.render(FlowFixture.state()))
    }

    private fun assertGolden(name: String, actual: String) {
        assertEquals(requireNotNull(javaClass.getResource("/$name")).readText(), actual, name)
    }
}
