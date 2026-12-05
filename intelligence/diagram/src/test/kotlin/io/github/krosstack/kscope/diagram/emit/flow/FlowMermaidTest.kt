package io.github.krosstack.kscope.diagram.emit.flow

import io.github.krosstack.kscope.diagram.flow.FlowArrow
import io.github.krosstack.kscope.diagram.flow.FlowCounts
import io.github.krosstack.kscope.diagram.flow.FlowOrderStep
import io.github.krosstack.kscope.diagram.flow.FlowStepKind
import io.github.krosstack.kscope.diagram.flow.role.Role
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

internal class FlowMermaidTest {
    @Test
    fun `each role has its own Mermaid shape`() {
        val shapes = listOf(
            "(\"name\")",
            "{{\"name\"}}",
            "[(\"name\")]",
            "[[\"name\"]]",
            "[\"name\"]",
            "([\"name\"])",
            "[/\"name\"/]",
            "[/\"name\"\\]",
            ">\"name\"]",
        )
        Role.entries.zip(shapes).forEach { (role, shape) ->
            val flow = FlowFixture.single().copy(boxes = listOf(FlowFixture.box("b0", "name", role)))
            assertTrue("b0$shape" in FlowMermaid.render(flow), role.name)
        }
    }

    @Test
    fun `each relationship uses its word and line style`() {
        val lines = listOf(
            "-->",
            "-. passes on .->",
            "-->|implemented natively by|",
            "-->|served by|",
            "-->|loads|",
            "-->|generates|",
            "-->|generated from|",
            "-. implemented by .->",
            "-. reads .->",
            "-->|queries|",
        )
        FlowStepKind.entries.zip(lines).forEach { (how, line) ->
            val flow = FlowFixture.function().copy(arrows = listOf(FlowArrow("b0", "b1", how)))
            assertTrue("b0 $line b1" in FlowMermaid.render(flow), how.name)
        }
    }

    @Test
    fun `syntax characters are escaped without cutting names or escaping the line break`() {
        val name = "`name with spaces` \"<topic>\"" + "x".repeat(100)
        val box = FlowFixture.single().boxes.single().copy(name = name, suffix = "(String)")
        val text = FlowMermaid.render(FlowFixture.single().copy(boxes = listOf(box)))
        val node = text.lineSequence().single { it.startsWith("    b0") }
        assertTrue("ForYouViewModel<br/>#96;name with spaces#96; #34;#60;topic#62;#34;" in node)
        assertTrue("x".repeat(100) + "(String)" in node)
        assertFalse("<topic>" in node)
    }

    @Test
    fun `outside names keep four then count the rest beside their box`() {
        val text = FlowMermaid.render(FlowFixture.function())
        assertTrue("b6_outside[\"launch, put, close, flush +1\"]:::outside" in text)
        assertTrue("b6 --- b6_outside" in text)
        assertEquals(1, text.lines().count { it.startsWith("classDef selected ") })
    }

    @Test
    fun `the title says the visible boxes and undrawn calls for cap or depth cuts`() {
        val cut = FlowFixture.single().let { flow ->
            flow.copy(boxes = flow.boxes.map { it.copy(moreCalls = 9) })
        }
        val title = "Flow of ForYouViewModel.updateTopicSelection: 1 box, 9 calls not drawn"
        assertTrue(title in FlowMermaid.render(cut))
        val read = FlowFixture.single().copy(counts = FlowCounts(1, isCutByReadLimit = true))
        val exhausted = "Flow of ForYouViewModel.updateTopicSelection: 1 box, the read limit ended the walk"
        assertTrue(exhausted in FlowMermaid.render(read))
    }

    @Test
    fun `zero counts print no omission comments and unused shapes are absent from the key`() {
        val text = FlowMermaid.render(FlowFixture.single())
        assertFalse("not drawn" in text)
        assertFalse("tests that start" in text)
        assertFalse("key: cylinder" in text)
        assertTrue("key: hexagon = view model" in text)
        assertTrue("flowchart TB" in text)
    }

    @Test
    fun `state boxes and arrows join the picture with a separate class`() {
        val text = FlowMermaid.render(FlowFixture.state())
        assertTrue("s0[/\"ForYouViewModel<br/>topics\"/]:::state" in text)
        assertTrue("b5 -. reads .-> s0" in text)
        assertTrue("1 property of the state not drawn" in text)
        assertTrue("1 property of the state not searched" in text)
    }

    @Test
    fun `every nonzero count has its own comment and doubles name their box`() {
        val text = FlowMermaid.render(FlowFixture.function())
        assertTrue("%% 2 tests that start it\n" in text)
        assertTrue("%% 3 starters not drawn\n" in text)
        assertTrue("%% Topics.setTopics: 1 implementation in test-support modules\n" in text)
        assertTrue("%% 2 member functions not walked\n" in FlowMermaid.render(FlowFixture.type()))
    }

    @Test
    fun `a query step reaches the table with a solid arrow and the word in front of its name`() {
        val flow = FlowFixture.function().copy(
            arrows = listOf(FlowArrow("b3", "b6", FlowStepKind.QUERIES)),
            order = listOf(FlowOrderStep("b3", "b6", FlowStepKind.QUERIES, depth = 1)),
        )
        val chart = FlowMermaid.render(flow)
        assertTrue("  b3 -->|queries| b6\n" in chart)
        assertTrue("%% key: solid arrow = queries\n" in chart)
        val sequence = SequenceMermaid.render(flow)
        assertTrue("p0->>p1: queries write\n" in sequence)
        assertTrue("%% key: solid message = queries\n" in sequence)
    }
}
