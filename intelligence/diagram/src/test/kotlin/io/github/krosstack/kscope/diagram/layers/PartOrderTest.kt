package io.github.krosstack.kscope.diagram.layers

import org.junit.jupiter.api.Test
import kotlin.test.assertEquals

internal class PartOrderTest {
    @Test
    fun `member order rule puts greatest outgoing minus incoming first`() {
        val result = LayerFixture("a>b", "b>c", "c>a", "a>c").build()
        assertEquals(listOf("a", "b", "c"), result.parts.single().members)
        assertEquals(listOf(0, 1, 2), listOf("a", "b", "c").map(result::layerOf))
    }

    @Test
    fun `member order rule lets score override alphabetical order`() {
        val result = LayerFixture("c>b", "b>a", "a>c", "c>a").build()
        assertEquals(listOf("c", "b", "a"), result.parts.single().members)
        assertEquals(listOf(2, 1, 0), listOf("a", "b", "c").map(result::layerOf))
    }

    @Test
    fun `member order rule breaks equal scores by name`() {
        val nodes = listOf(LayerNode("a", "Zulu"), LayerNode("b", "Alpha"), LayerNode("c", "Middle"))
        val result = Layers.of(nodes, LayerFixture("a>b", "b>c", "c>a").edges)
        assertEquals(listOf("b", "c", "a"), result.parts.single().members)
    }

    @Test
    fun `member order rule breaks equal scores and names by key`() {
        val nodes = listOf(LayerNode("c", "same"), LayerNode("b", "same"), LayerNode("a", "same"))
        val result = Layers.of(nodes, LayerFixture("a>b", "b>c", "c>a").edges)
        assertEquals(listOf("a", "b", "c"), result.parts.single().members)
    }

    @Test
    fun `back edge rule selects exactly internal edges pointing upward`() {
        val result = LayerFixture("a>b", "b>c", "c>a", "a>c", "c>b", "c>d").build()
        assertEquals(listOf("a", "c", "b"), result.parts.first().members)
        assertEquals(setOf(LayerEdge("b", "c"), LayerEdge("c", "a")), result.back)
    }

    @Test
    fun `member order rule ignores edges outside the part when scoring`() {
        val result = LayerFixture("a>b", "b>a", "b>c", "b>d", "x>a").build()
        assertEquals(listOf("a", "b"), result.partOf("a")?.members)
    }
}
