package io.github.krosstack.kscope.diagram.emit.flow

import io.github.krosstack.kscope.diagram.DiagramBuilder
import io.github.krosstack.kscope.diagram.flow.FlowCounts
import io.github.krosstack.kscope.diagram.flow.FlowRequest
import io.github.krosstack.kscope.diagram.flow.FlowResult
import io.github.krosstack.kscope.diagram.flow.role.Role
import io.github.krosstack.kscope.diagram.flow.walk.FlowGraph
import io.github.krosstack.kscope.diagram.flow.walk.FlowWorld
import io.github.krosstack.kscope.spi.graph.GraphReader
import io.github.krosstack.kscope.spi.graph.WorkspaceStructure
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

internal class FlowWordingTest {
    @Test
    fun `all counts choose singular and plural in labels titles and comments`() {
        listOf(1, 2).forEach { count ->
            val plural = if (count == 1) "" else "s"
            val flow = FlowFixture.single().let {
                it.copy(
                    boxes = it.boxes.map { box -> box.copy(moreCalls = count, testDoubles = count) },
                    counts = FlowCounts(
                        count,
                        testStarters = count,
                        moreStarters = count,
                        stateNotDrawn = count,
                        stateNotSearched = count,
                        members = count,
                    ),
                )
            }
            val expected = listOf(
                "$count call$plural not drawn",
                "$count starter$plural not drawn",
                "$count implementation$plural in test-support modules",
                "$count member function$plural not walked",
                if (count == 1) "1 test that starts it" else "2 tests that start it",
                if (count == 1) "1 property of the state not drawn" else "2 properties of the state not drawn",
                if (count == 1) "1 property of the state not searched" else "2 properties of the state not searched",
            )
            listOf(FlowMermaid.render(flow), FlowDot.render(flow), SequenceMermaid.render(flow)).forEach { text ->
                expected.forEach { phrase -> assertTrue(phrase in text, phrase) }
                assertTrue(": 1 box, $count call$plural not drawn" in text)
            }
            assertTrue("+$count call$plural" in FlowMermaid.render(flow))
            assertTrue("+$count call$plural" in FlowDot.render(flow))
        }
    }

    @Test
    fun `keys describe visible shapes before the shared role words`() {
        val shapes = listOf(
            "rounded box = UI function",
            "hexagon = view model",
            "cylinder = database access",
            "box with double sides = interface",
            "box = class",
            "box with round ends = function",
            "slanted box = property",
            "trapezoid = test",
            "box with a point = generated or native",
        )
        Role.entries.zip(shapes).forEach { (role, key) ->
            val flow = FlowFixture.single().copy(boxes = listOf(FlowFixture.box("b0", "name", role)))
            assertTrue("%% key: $key\n" in FlowMermaid.render(flow), key)
        }
    }

    @Test
    fun `outside ownership has a visible line and its own key`() {
        val flow = FlowFixture.function()
        assertTrue("%% key: plain line = outside names of this box\n" in FlowMermaid.render(flow))
        assertTrue("// key: plain line = outside names of this box\n" in FlowDot.render(flow))
    }

    @Test
    fun `emitters keep root project labels chosen by the real walk`() {
        for (repositoryCount in 1..2) {
            val world = FlowWorld()
            val root = world.function("start")
            if (repositoryCount == 2) world.world.directories["beta"] = "beta"
            val delegate = FlowGraph(world.world)
            val graph = object : GraphReader by delegate {
                override fun structure(): WorkspaceStructure {
                    val structure = delegate.structure()
                    return structure.copy(modules = structure.modules.map { it.copy(path = ":") })
                }
            }
            val flow = (DiagramBuilder(graph).flow(FlowRequest(root.value)) as FlowResult.Built).flow
            val label = if (repositoryCount == 1) "root project" else "alpha"
            assertEquals(label, flow.bands.single().label)
            assertTrue("subgraph band_0[\"$label\"]" in FlowMermaid.render(flow))
            assertTrue("label=\"$label\";" in FlowDot.render(flow))
        }
    }

    @Test
    fun `DOT keys describe their visible shapes with the same role words`() {
        val keys = listOf(
            "tabbed box = UI function",
            "hexagon = view model",
            "cylinder = database access",
            "box with double sides = interface",
            "box = class",
            "rounded box = function",
            "slanted box = property",
            "trapezoid = test",
            "box with a point = generated or native",
        )
        Role.entries.zip(keys).forEach { (role, key) ->
            val flow = FlowFixture.single().copy(boxes = listOf(FlowFixture.box("b0", "name", role)))
            assertTrue("// key: $key\n" in FlowDot.render(flow), key)
        }
    }
}
