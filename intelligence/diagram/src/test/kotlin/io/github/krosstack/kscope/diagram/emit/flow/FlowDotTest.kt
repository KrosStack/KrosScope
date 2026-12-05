package io.github.krosstack.kscope.diagram.emit.flow

import io.github.krosstack.kscope.diagram.flow.FlowArrow
import io.github.krosstack.kscope.diagram.flow.FlowStepKind
import io.github.krosstack.kscope.diagram.flow.role.Role
import org.junit.jupiter.api.Test
import kotlin.test.assertTrue

internal class FlowDotTest {
    @Test
    fun `each role has its own DOT shape`() {
        val shapes = listOf(
            "shape=tab",
            "shape=hexagon",
            "shape=cylinder",
            "shape=box, peripheries=2",
            "shape=box",
            "shape=box, style=rounded",
            "shape=parallelogram",
            "shape=trapezium",
            "shape=cds",
        )
        Role.entries.zip(shapes).forEach { (role, shape) ->
            val flow = FlowFixture.single().copy(boxes = listOf(FlowFixture.box("b0", "name", role)))
            assertTrue("b0 [label=\"name\", $shape];" in FlowDot.render(flow), role.name)
        }
    }

    @Test
    fun `DOT quotes backslashes and newlines are escaped`() {
        val flow = FlowFixture.single().let { flow ->
            flow.copy(boxes = listOf(flow.boxes.single().copy(name = "a\"b\\c")))
        }
        assertTrue("a\\\"b\\\\c" in FlowDot.render(flow))
        assertTrue("ForYouViewModel\\n" in FlowDot.render(flow))
    }

    @Test
    fun `outside notes selected borders and state are drawn`() {
        val text = FlowDot.render(FlowFixture.function())
        assertTrue("shape=note, style=dashed" in text)
        assertTrue("penwidth=3" in text)
        assertTrue("b6 -> b6_outside [arrowhead=none];" in text)
        assertTrue("color=blue" in FlowDot.render(FlowFixture.state()))
    }

    @Test
    fun `each relationship has its word and only the three dotted kinds are dotted`() {
        val labels = listOf(
            "",
            "passes on",
            "implemented natively by",
            "served by",
            "loads",
            "generates",
            "generated from",
            "implemented by",
            "reads",
            "queries",
        )
        FlowStepKind.entries.zip(labels).forEach { (how, word) ->
            val flow = FlowFixture.function().copy(arrows = listOf(FlowArrow("b0", "b1", how)))
            val line = FlowDot.render(flow).lineSequence().single { it.startsWith("  b0 -> b1") }
            if (word.isEmpty()) {
                assertTrue("label=" !in line)
            } else {
                assertTrue("label=\"$word\"" in line)
            }
            val dotted = how in setOf(FlowStepKind.PASSES, FlowStepKind.IMPLEMENTED, FlowStepKind.READS)
            assertTrue(("style=dotted" in line) == dotted)
        }
    }
}
