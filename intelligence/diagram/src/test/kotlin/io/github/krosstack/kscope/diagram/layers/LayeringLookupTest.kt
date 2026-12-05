package io.github.krosstack.kscope.diagram.layers

import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

internal class LayeringLookupTest {
    @Test
    fun `lookup rule finds each circle member and its layer`() {
        val result = LayerFixture("a>b", "b>a", "b>c").build()
        assertEquals(0, result.layerOf("a"))
        assertEquals(1, result.layerOf("b"))
        assertEquals(LayerPart(listOf("a", "b"), 0), result.partOf("a"))
        assertSame(result.partOf("a"), result.partOf("b"))
        assertTrue(result.isInCycle(LayerEdge("a", "b")))
        assertTrue(result.isInCycle(LayerEdge("b", "a")))
    }

    @Test
    fun `lookup rule finds a single node without calling its edges cyclic`() {
        val result = LayerFixture("a>b", "b>a", "b>c").build()
        assertEquals(2, result.layerOf("c"))
        assertEquals(LayerPart(listOf("c"), 2), result.partOf("c"))
        assertFalse(result.isInCycle(LayerEdge("b", "c")))
        assertFalse(result.isInCycle(LayerEdge("c", "c")))
    }

    @Test
    fun `lookup rule returns absence for an unknown node`() {
        val result = LayerFixture("a>b", "b>a").build()
        assertNull(result.layerOf("missing"))
        assertNull(result.partOf("missing"))
        assertFalse(result.isInCycle(LayerEdge("a", "missing")))
        assertFalse(result.isInCycle(LayerEdge("missing", "a")))
        assertFalse(result.isInCycle(LayerEdge("missing", "missing")))
    }

    @Test
    fun `cycle lookup rule checks membership rather than edge presence`() {
        val result = LayerFixture("a>b", "b>c", "c>a").build()
        assertTrue(result.isInCycle(LayerEdge("a", "c")))
    }
}
