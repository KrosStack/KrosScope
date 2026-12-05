package io.github.krosstack.kscope.diagram.layers

import org.junit.jupiter.api.Test
import kotlin.test.assertEquals

internal class LayersOrderTest {
    @Test
    fun `input order rule preserves all values for reversed and fixed mixed inputs`() {
        val fixture = LayerFixture("a>b", "b>a", "a>c", "b>c", "a>d", "d>c", "x>c")
        val nodes = fixture.nodes + LayerNode("isolated", "Alpha")
        val expected = Layers.of(nodes, fixture.edges)
        val reversed = Layers.of(nodes.reversed(), fixture.edges.reversed())
        val mixedNodes = listOf(3, 0, 5, 2, 1, 4).map(nodes::get)
        val mixedEdges = listOf(4, 1, 6, 0, 5, 2, 3).map(fixture.edges::get)
        val mixed = Layers.of(mixedNodes, mixedEdges)
        assertEquals(expected, reversed)
        assertEquals(expected, mixed)
        assertEquals(expected.back.toList(), reversed.back.toList())
        assertEquals(expected.back.toList(), mixed.back.toList())
        assertEquals(expected.shortcuts.toList(), reversed.shortcuts.toList())
        assertEquals(expected.shortcuts.toList(), mixed.shortcuts.toList())
    }

    @Test
    fun `part order rule sorts by top then first member name and key`() {
        val nodes = listOf(LayerNode("a", "Zulu"), LayerNode("b", "Alpha"), LayerNode("c", "Alpha"))
        val result = Layers.of(nodes, emptyList())
        assertEquals(
            listOf(LayerPart(listOf("b"), 0), LayerPart(listOf("c"), 0), LayerPart(listOf("a"), 0)),
            result.parts,
        )
    }

    @Test
    fun `part order rule uses the first standing member rather than the smallest name`() {
        val fixture = LayerFixture("c>b", "b>a", "a>c", "c>a")
        val nodes = fixture.nodes + LayerNode("middle", "bb")
        val result = Layers.of(nodes, fixture.edges)
        assertEquals(listOf(LayerPart(listOf("middle"), 0), LayerPart(listOf("c", "b", "a"), 0)), result.parts)
    }
}
