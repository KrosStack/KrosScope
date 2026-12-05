package io.github.krosstack.kscope.diagram.flow.walk.layout

import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

internal class FlowLayersTest {
    @Test
    fun `a downstream node follows every node of a cycle even when discovered before the cycle`() {
        val keys = listOf("root", "last", "first", "second")
        val edges = listOf(
            "root" to "last",
            "root" to "first",
            "first" to "second",
            "second" to "first",
            "second" to "last",
        )
        val layers = FlowLayers(keys, edges).layers()
        assertTrue(layers.getValue("last") > layers.getValue("second"))
        assertTrue(layers.getValue("second") > layers.getValue("first"))
        assertTrue(layers.getValue("first") > layers.getValue("root"))
    }

    @Test
    fun `cycle layers depend on discovery order and not edge order`() {
        val keys = listOf("root", "first", "second", "last")
        val edges = listOf("root" to "first", "first" to "second", "second" to "first", "second" to "last")
        assertEquals(FlowLayers(keys, edges).layers(), FlowLayers(keys, edges.reversed()).layers())
    }
}
