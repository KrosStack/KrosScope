package io.github.krosstack.kscope.diagram.layers

internal class LayerFixture(vararg arrows: String) {
    val edges = arrows.map { arrow ->
        val ends = arrow.split('>')
        LayerEdge(ends[0], ends[1])
    }
    val nodes = edges.flatMap { listOf(it.from, it.to) }.distinct().map { LayerNode(it, it) }

    fun build(): Layering = Layers.of(nodes, edges)
}
