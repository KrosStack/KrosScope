package io.github.krosstack.kscope.diagram.layers

import org.junit.jupiter.api.Test
import kotlin.test.assertEquals

internal class LayersScaleTest {
    @Test
    fun `iterative parts and tops rules handle a chain of five thousand`() {
        val nodes = (0 until 5_000).map { LayerNode(it.toString(), it.toString()) }
        val edges = (0 until nodes.lastIndex).map { LayerEdge(it.toString(), (it + 1).toString()) }
        val result = Layers.of(nodes, edges)
        assertEquals((0 until 5_000).toList(), nodes.map { result.layerOf(it.key) })
        assertEquals(nodes.mapIndexed { index, node -> LayerPart(listOf(node.key), index) }, result.parts)
        assertEquals(emptySet(), result.back)
        assertEquals(emptySet(), result.shortcuts)
    }

    @Test
    fun `reachability rule keeps exactly chain edges in a dense forward graph`() {
        val nodes = (0 until 2_000).map { LayerNode(it.toString(), it.toString()) }
        val edges = nodes.indices.flatMap { from ->
            (1..5).mapNotNull { step ->
                (from + step).takeIf { it < nodes.size }?.let { to -> LayerEdge(from.toString(), to.toString()) }
            }
        }
        val chain = (0 until nodes.lastIndex).map { LayerEdge(it.toString(), (it + 1).toString()) }.toSet()
        val result = Layers.of(nodes, edges)
        assertEquals(chain, edges.toSet() - result.shortcuts)
        assertEquals(edges.toSet() - chain, result.shortcuts)
        assertEquals(nodes.indices.toList(), nodes.map { result.layerOf(it.key) })
        assertEquals(emptySet(), result.back)
    }
}
