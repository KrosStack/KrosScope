package io.github.krosstack.kscope.diagram.build

import io.github.krosstack.kscope.diagram.Diagram
import io.github.krosstack.kscope.diagram.DiagramBuilder
import io.github.krosstack.kscope.diagram.DiagramGraph
import io.github.krosstack.kscope.diagram.DiagramKind
import io.github.krosstack.kscope.diagram.DiagramRequest
import io.github.krosstack.kscope.diagram.DiagramResult
import io.github.krosstack.kscope.diagram.DrawnState
import io.github.krosstack.kscope.diagram.emit.structure.StructureMermaid
import io.github.krosstack.kscope.diagram.moduleFacts
import io.github.krosstack.kscope.model.ReasonCode
import io.github.krosstack.kscope.model.Resolution
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

internal class StructureCutTest {
    private val request = DiagramRequest(DiagramKind.MODULES, node = ":a", withUnresolved = true)

    @Test
    fun `a middle prefix fits even when the whole picture and the empty prefix do not`() {
        val diagram = assertIs<DiagramResult.Built>(builder().build(request.copy(characters = 284))).diagram
        assertEquals(284, StructureMermaid.render(diagram).length)
        assertEquals(1, diagram.edges.size)
        assertEquals(listOf(":a", ":b"), diagram.nodes.map { it.label })
        assertTrue(diagram.reasons.isEmpty())
        assertEquals(1, diagram.omitted.unresolved)
        assertEquals(284, diagram.omitted.characterLimit)
    }

    @Test
    fun `one character below the middle prefix reports its true minimum`() {
        assertEquals(DiagramResult.BudgetTooSmall(284), builder().build(request.copy(characters = 283)))
    }

    @Test
    fun `a budget that fits the whole picture keeps every line`() {
        val builder = builder()
        val whole = assertIs<DiagramResult.Built>(builder.build(request))
        assertEquals(419, StructureMermaid.render(whole.diagram).length)
        for (budget in listOf(419, 420, 500)) {
            assertEquals(whole, builder.build(request.copy(characters = budget)))
        }
    }

    @Test
    fun `a budget below every candidate reports the smallest measured candidate`() {
        assertEquals(DiagramResult.BudgetTooSmall(284), builder().build(request.copy(characters = 100)))
    }

    @Test
    fun `the line limit bounds the prefixes before the character limit is measured`() {
        val diagram = assertIs<DiagramResult.Built>(
            builder().build(request.copy(links = 1, characters = 284)),
        ).diagram
        assertEquals(1, diagram.edges.size)
        assertTrue(diagram.reasons.isEmpty())
        assertEquals(1, diagram.omitted.linkLimit)
        assertEquals(null, diagram.omitted.characterLimit)
    }

    @Test
    fun `the module minimum reported for one character fits and one less has the same minimum`() {
        val diagram = minimumPicture(DiagramBuilder(DiagramGraph()), DiagramRequest(DiagramKind.MODULES))
        assertEquals(StructureMermaid.render(diagram).length, diagram.omitted.characterLimit)
    }

    @Test
    fun `the component minimum reported for one character fits and one less has the same minimum`() {
        val diagram = minimumPicture(DiagramBuilder(DiagramGraph()), DiagramRequest(DiagramKind.COMPONENTS))
        assertEquals(StructureMermaid.render(diagram).length, diagram.omitted.characterLimit)
    }

    @Test
    fun `a one digit limit reports an accepted minimum above three digits`() {
        val selected = ":" + "a".repeat(1_000)
        val facts = moduleFacts(selected, ":" + "b".repeat(1_000))
        facts.links += facts.link(0, 1)
        val diagram = minimumPicture(
            DiagramBuilder(DiagramGraph(fixture = facts)),
            DiagramRequest(DiagramKind.MODULES, node = selected),
        )
        val size = StructureMermaid.render(diagram).length
        assertTrue(size > 999)
        assertEquals(size, diagram.omitted.characterLimit)
    }

    @Test
    fun `the uncut picture supplies the minimum when omission sentences would be longer`() {
        val facts = moduleFacts(":a", ":b")
        facts.links += facts.link(0, 1)
        val builder = DiagramBuilder(DiagramGraph(fixture = facts))
        val request = DiagramRequest(DiagramKind.MODULES)
        val whole = assertIs<DiagramResult.Built>(builder.build(request)).diagram
        assertEquals(whole, minimumPicture(builder, request))
        assertEquals(null, whole.omitted.characterLimit)
    }

    private fun minimumPicture(builder: DiagramBuilder, request: DiagramRequest): Diagram {
        val minimum = assertIs<DiagramResult.BudgetTooSmall>(
            builder.build(request.copy(characters = 1)),
        ).minimumCharacters
        val diagram = assertIs<DiagramResult.Built>(builder.build(request.copy(characters = minimum))).diagram
        assertEquals(minimum, StructureMermaid.render(diagram).length)
        assertEquals(
            DiagramResult.BudgetTooSmall(minimum),
            builder.build(request.copy(characters = minimum - 1)),
        )
        return diagram
    }

    private fun builder(): DiagramBuilder {
        val facts = moduleFacts(":a", ":b")
        facts.links += facts.link(0, 1)
        facts.links += facts.link(1, 0, DrawnState.UNRESOLVED).copy(
            resolution = Resolution.Unresolved("missing", ReasonCode("missing")),
        )
        return DiagramBuilder(DiagramGraph(fixture = facts))
    }
}
