package io.github.krosstack.kscope.diagram

import io.github.krosstack.kscope.diagram.emit.structure.StructureMermaid
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

internal class BudgetTest {
    @Test
    fun `link budgets count dropped lines by weakest state and remove unused boxes`() {
        val full = build()
        val cut = build(DiagramRequest(DiagramKind.MODULES, links = 4))
        assertEquals(4, cut.edges.size)
        assertEquals(5, cut.omitted.linksByState.values.sum())
        DrawnState.entries.forEach { state ->
            assertEquals(
                full.edges.count { it.weakest == state },
                cut.edges.count { it.weakest == state } + (cut.omitted.linksByState[state] ?: 0),
            )
        }
        assertEquals(6, cut.omitted.nodes)
        val text = StructureMermaid.render(cut)
        assertTrue("5 dependencies are left out by the limit of 4 lines (--links)." in text)
        assertTrue("6 modules without a drawn dependency are left out with them." in text)
    }

    @Test
    fun `character budgets include the complete text and identify the character limit`() {
        val full = StructureMermaid.render(build())
        val budget = full.length - 1
        val cut = build(DiagramRequest(DiagramKind.MODULES, characters = budget))
        assertTrue(StructureMermaid.render(cut).length <= budget)
        assertTrue(cut.edges.size < 9)
        assertEquals(budget, cut.omitted.characterLimit)
        assertTrue("characters (--characters)." in StructureMermaid.render(cut))
    }

    @Test
    fun `a character cut after a line cut reports the character limit`() {
        val byLines = build(DiagramRequest(DiagramKind.MODULES, links = 4))
        val budget = StructureMermaid.render(byLines).length - 1
        val cut = build(DiagramRequest(DiagramKind.MODULES, links = 4, characters = budget))
        assertEquals(null, cut.omitted.linkLimit)
        assertEquals(budget, cut.omitted.characterLimit)
        assertTrue(StructureMermaid.render(cut).length <= budget)
    }

    @Test
    fun `a shortcut stays counted when a budget removes the path that gives it`() {
        val cut = build(DiagramRequest(DiagramKind.MODULES, links = 1))
        assertEquals(1, cut.omitted.shortcuts)
        assertTrue(
            "1 dependency follows from other dependencies and is left out; --all draws it." in
                StructureMermaid.render(cut),
        )
    }

    @Test
    fun `nodes left out with one cut dependency refer to it in both diagram kinds`() {
        val facts = DiagramFacts().apply {
            clear()
            addModule(":a")
            addModule(":b", repository = 1)
            links += link(0, 1)
        }
        for ((kind, unit) in listOf(DiagramKind.MODULES to "modules", DiagramKind.COMPONENTS to "repositories")) {
            val diagram = (
                DiagramBuilder(DiagramGraph(fixture = facts)).build(
                    DiagramRequest(kind, links = 0),
                ) as DiagramResult.Built
                ).diagram
            assertEquals(2, diagram.omitted.nodes)
            assertTrue("2 $unit without a drawn" in StructureMermaid.render(diagram))
            assertTrue("are left out with it." in StructureMermaid.render(diagram))
        }
    }

    private fun build(request: DiagramRequest = DiagramRequest(DiagramKind.MODULES)): Diagram =
        (DiagramBuilder(DiagramGraph()).build(request) as DiagramResult.Built).diagram
}
