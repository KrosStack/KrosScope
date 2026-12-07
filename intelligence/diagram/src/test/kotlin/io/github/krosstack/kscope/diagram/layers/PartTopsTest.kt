package io.github.krosstack.kscope.diagram.layers

import org.junit.jupiter.api.Test
import kotlin.test.assertEquals

internal class PartTopsTest {
    @Test
    fun `tops rule puts a chain on successive layers`() {
        val result = LayerFixture("a>b", "b>c").build()
        assertEquals(listOf(0, 1, 2), listOf("a", "b", "c").map(result::layerOf))
    }

    @Test
    fun `tops rule puts the bottom of a diamond on layer two`() {
        val result = LayerFixture("a>b", "a>c", "b>d", "c>d").build()
        assertEquals(listOf(0, 1, 1, 2), listOf("a", "b", "c", "d").map(result::layerOf))
    }

    @Test
    fun `tops rule uses the longest path`() {
        val result = LayerFixture("a>b", "b>c", "a>c").build()
        assertEquals(listOf(0, 1, 2), listOf("a", "b", "c").map(result::layerOf))
    }

    @Test
    fun `tops rule reserves every layer occupied by a circle`() {
        val result = LayerFixture("a>b", "b>a", "a>c").build()
        assertEquals(listOf(0, 1, 2), listOf("a", "b", "c").map(result::layerOf))
    }

    @Test
    fun `push down rule moves a source next to its dependency`() {
        val result = LayerFixture("a>b", "b>c", "x>c").build()
        assertEquals(listOf(0, 1, 2, 1), listOf("a", "b", "c", "x").map(result::layerOf))
    }

    @Test
    fun `push down rule leaves an isolated node on zero`() {
        val fixture = LayerFixture("a>b", "b>c")
        val result = Layers.of(fixture.nodes + LayerNode("x", "x"), fixture.edges)
        assertEquals(listOf(0, 1, 2, 0), listOf("a", "b", "c", "x").map(result::layerOf))
    }

    @Test
    fun `push down rule never moves a part with something above it`() {
        val result = LayerFixture("a>b", "b>d", "x>y", "y>z", "z>d").build()
        assertEquals(listOf(0, 1, 3, 0, 1, 2), listOf("a", "b", "d", "x", "y", "z").map(result::layerOf))
    }

    @Test
    fun `push down rule uses the nearest direct dependency and the whole source size`() {
        val result = LayerFixture("a>b", "b>c", "c>d", "d>e", "x>y", "y>x", "x>d", "y>e").build()
        assertEquals(listOf(0, 1, 2, 3, 4, 1, 2), listOf("a", "b", "c", "d", "e", "x", "y").map(result::layerOf))
    }
}
