package io.github.krosstack.kscope.diagram

import io.github.krosstack.kscope.diagram.emit.structure.StructureMermaid
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

internal class FloorTest {
    @Test
    fun `zero drawn lines leave no summary boxes`() {
        for (kind in listOf(DiagramKind.MODULES, DiagramKind.COMPONENTS)) {
            val diagram = (
                DiagramBuilder(DiagramGraph()).build(
                    DiagramRequest(kind, links = 0),
                ) as DiagramResult.Built
                ).diagram
            assertTrue(diagram.nodes.isEmpty())
            assertTrue(diagram.reasons.isEmpty())
            assertTrue(diagram.groups.isEmpty())
        }
    }

    @Test
    fun `the floor matches its golden`() {
        val floor = (
            DiagramBuilder(DiagramGraph()).build(
                DiagramRequest(DiagramKind.MODULES, links = 0),
            ) as DiagramResult.Built
            ).diagram
        assertEquals(requireNotNull(javaClass.getResource("/floor.mmd")).readText(), StructureMermaid.render(floor))
    }

    @Test
    fun `the exact character floor succeeds and one character less returns its measured size`() {
        val builder = DiagramBuilder(DiagramGraph())
        val refused = builder.build(
            DiagramRequest(DiagramKind.MODULES, characters = 100),
        ) as DiagramResult.BudgetTooSmall
        val minimum = refused.minimumCharacters
        val floor = builder.build(DiagramRequest(DiagramKind.MODULES, characters = minimum)) as DiagramResult.Built
        assertEquals(minimum, StructureMermaid.render(floor.diagram).length)
        assertEquals(
            DiagramResult.BudgetTooSmall(minimum),
            builder.build(
                DiagramRequest(DiagramKind.MODULES, characters = minimum - 1),
            ),
        )
    }

    @Test
    fun `a selected module survives a budget cut`() {
        val diagram = (
            DiagramBuilder(DiagramGraph()).build(
                DiagramRequest(DiagramKind.MODULES, node = ":module9", links = 0),
            ) as DiagramResult.Built
            ).diagram
        assertEquals(listOf(":module9"), diagram.nodes.map { it.label })
        assertTrue(diagram.nodes.single().selected)
    }

    @Test
    fun `a zero line limit reports the floor that retains the line limit sentence`() {
        val builder = DiagramBuilder(DiagramGraph())
        val request = DiagramRequest(DiagramKind.MODULES, links = 0)
        val floor = builder.build(request) as DiagramResult.Built
        val minimum = StructureMermaid.render(floor.diagram).length
        assertEquals(floor, builder.build(request.copy(characters = minimum)))
        assertEquals(
            DiagramResult.BudgetTooSmall(minimum),
            builder.build(request.copy(characters = minimum - 1)),
        )
    }
}
