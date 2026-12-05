package io.github.krosstack.kscope.diagram.emit.structure

import io.github.krosstack.kscope.diagram.Diagram
import io.github.krosstack.kscope.diagram.DiagramBuilder
import io.github.krosstack.kscope.diagram.DiagramFacts
import io.github.krosstack.kscope.diagram.DiagramGraph
import io.github.krosstack.kscope.diagram.DiagramKind
import io.github.krosstack.kscope.diagram.DiagramRequest
import io.github.krosstack.kscope.diagram.DiagramResult
import io.github.krosstack.kscope.diagram.moduleFacts
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals

internal class StructureTitleTest {
    @Test
    fun `a single repository uses its name and singular dependencies`() {
        val facts = moduleFacts(":a", ":b")
        facts.links += facts.link(0, 1)
        assertEquals("alpha: 2 modules, 1 dependency", build(facts).title)
        assertEquals("alpha: 1 module, 0 dependencies", build(moduleFacts(":")).title)
    }

    @Test
    fun `shortcuts belong to the total and tests belong only when requested`() {
        assertEquals("2 repositories: 10 modules, 9 of 10 dependencies drawn", build().title)
        assertEquals(
            "2 repositories: 10 modules, 10 dependencies",
            build(request = DiagramRequest(DiagramKind.MODULES, withShortcuts = true)).title,
        )
        assertEquals(
            "2 repositories: 10 modules, 10 of 11 dependencies drawn",
            build(request = DiagramRequest(DiagramKind.MODULES, withTests = true)).title,
        )
    }

    @Test
    fun `reason arrows never enter the drawn count or total of either title`() {
        assertEquals(
            "2 repositories: 10 modules, 9 of 10 dependencies drawn",
            build(request = DiagramRequest(DiagramKind.MODULES, withUnresolved = true)).title,
        )
        assertEquals(
            "2 repositories, 6 connections",
            build(request = DiagramRequest(DiagramKind.COMPONENTS, withUnresolved = true)).title,
        )
    }

    @Test
    fun `a budget title counts the modules that remain and the original pairs`() {
        val diagram = build(request = DiagramRequest(DiagramKind.MODULES, links = 4))
        assertEquals("2 repositories: 4 of 10 modules, 4 of 10 dependencies drawn", diagram.title)
    }

    @Test
    fun `a named module title uses the step count at one and two`() {
        assertEquals(
            "Modules within 1 step of :module0: 4 modules, 4 dependencies",
            build(request = DiagramRequest(DiagramKind.MODULES, node = ":module0")).title,
        )
        val facts = moduleFacts(":a", ":b", ":c")
        facts.links += listOf(facts.link(0, 1), facts.link(1, 2))
        assertEquals(
            "Modules within 2 steps of :a: 3 modules, 2 dependencies",
            build(facts, DiagramRequest(DiagramKind.MODULES, node = ":a", depth = 2)).title,
        )
    }

    @Test
    fun `component titles use repositories and connections including cut totals`() {
        assertEquals("2 repositories, 6 connections", build(request = DiagramRequest(DiagramKind.COMPONENTS)).title)
        assertEquals(
            "2 repositories, 4 of 6 connections drawn",
            build(request = DiagramRequest(DiagramKind.COMPONENTS, links = 4)).title,
        )
        assertEquals(
            "1 repository, 0 connections",
            build(
                moduleFacts(":a"),
                DiagramRequest(DiagramKind.COMPONENTS),
            ).title,
        )
    }

    private fun build(
        facts: DiagramFacts = DiagramFacts(),
        request: DiagramRequest = DiagramRequest(DiagramKind.MODULES),
    ): Diagram = (DiagramBuilder(DiagramGraph(fixture = facts)).build(request) as DiagramResult.Built).diagram
}
