package io.github.krosstack.kscope.diagram.layers

import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

internal class StrongPartsTest {
    @Test
    fun `parts rule keeps nodes without edges separate`() {
        val nodes = listOf(LayerNode("b", "b"), LayerNode("a", "a"))
        assertEquals(listOf(LayerPart(listOf("a"), 0), LayerPart(listOf("b"), 0)), Layers.of(nodes, emptyList()).parts)
    }

    @Test
    fun `parts rule keeps a chain separate`() {
        val result = LayerFixture("a>b", "b>c").build()
        assertEquals(
            listOf(LayerPart(listOf("a"), 0), LayerPart(listOf("b"), 1), LayerPart(listOf("c"), 2)),
            result.parts,
        )
    }

    @Test
    fun `parts rule groups a circle of three`() {
        val result = LayerFixture("a>b", "b>c", "c>a").build()
        assertEquals(listOf(LayerPart(listOf("a", "b", "c"), 0)), result.parts)
    }

    @Test
    fun `parts rule separates circles joined by one edge`() {
        val result = LayerFixture("a>b", "b>a", "b>c", "c>d", "d>c").build()
        assertEquals(listOf(LayerPart(listOf("a", "b"), 0), LayerPart(listOf("c", "d"), 2)), result.parts)
    }

    @Test
    fun `parts rule separates a circle from its tail`() {
        val result = LayerFixture("a>b", "b>a", "b>c").build()
        assertEquals(listOf(LayerPart(listOf("a", "b"), 0), LayerPart(listOf("c"), 2)), result.parts)
    }

    @Test
    fun `cleaning rule ignores unknown endpoints and self edges`() {
        val nodes = listOf(LayerNode("a", "a"), LayerNode("b", "b"))
        val edges = listOf(LayerEdge("a", "missing"), LayerEdge("missing", "b"), LayerEdge("a", "a"))
        assertEquals(
            Layering(listOf(LayerPart(listOf("a"), 0), LayerPart(listOf("b"), 0)), emptySet(), emptySet()),
            Layers.of(nodes, edges),
        )
    }

    @Test
    fun `cleaning rule rejects duplicate keys and names the key`() {
        val nodes = listOf(LayerNode("duplicate", "first"), LayerNode("duplicate", "second"))
        val failure = assertFailsWith<IllegalArgumentException> { Layers.of(nodes, emptyList()) }
        assertTrue(failure.message.orEmpty().contains("duplicate"))
    }

    @Test
    fun `cleaning rule counts equal edges once for member ordering`() {
        val fixture = LayerFixture("a>b", "b>c", "c>a")
        val result = Layers.of(fixture.nodes, fixture.edges + fixture.edges.first())
        assertEquals(fixture.build(), result)
        assertEquals(listOf("a", "b", "c"), result.parts.single().members)
    }

    @Test
    fun `parts rule accepts an empty graph`() {
        assertEquals(Layering(emptyList(), emptySet(), emptySet()), Layers.of(emptyList(), emptyList()))
    }
}
