package io.github.krosstack.kscope.diagram

import io.github.krosstack.kscope.diagram.emit.DiagramJson
import io.github.krosstack.kscope.diagram.emit.structure.StructureDot
import io.github.krosstack.kscope.diagram.emit.structure.StructureMermaid
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals

internal class ShuffleInvarianceTest {
    @Test
    fun `input permutations preserve bytes in every format including cut diagrams`() {
        for (kind in listOf(DiagramKind.MODULES, DiagramKind.COMPONENTS)) {
            for (links in listOf(0, 3, 300)) {
                val request = DiagramRequest(
                    kind,
                    links = links,
                    withTests = true,
                    withShortcuts = true,
                    withUnresolved = true,
                )
                val diagrams = (0..2).map {
                    (DiagramBuilder(DiagramGraph(it)).build(request) as DiagramResult.Built).diagram
                }
                assertEquals(1, diagrams.map { StructureMermaid.render(it) }.distinct().size)
                assertEquals(1, diagrams.map { StructureDot.render(it) }.distinct().size)
                assertEquals(1, diagrams.map { DiagramJson.render(it) }.distinct().size)
            }
        }
    }

    @Test
    fun `group collapse and opening preserve bytes across three reader orders`() {
        for (node in listOf(null, "core")) {
            val diagrams = (0..2).map { order ->
                (
                    DiagramBuilder(DiagramGraph(order, groupedFacts())).build(
                        DiagramRequest(DiagramKind.MODULES, node = node),
                    ) as DiagramResult.Built
                    ).diagram
            }
            assertEquals(1, diagrams.map { StructureMermaid.render(it) }.distinct().size)
            assertEquals(1, diagrams.map { StructureDot.render(it) }.distinct().size)
            assertEquals(1, diagrams.map { DiagramJson.render(it) }.distinct().size)
        }
    }
}
