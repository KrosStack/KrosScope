package io.github.krosstack.kscope.diagram.layers

internal object PartTops {
    internal fun of(graph: PartGraph): IntArray {
        val tops = IntArray(graph.members.size)
        for (part in graph.order) {
            val bottom = tops[part] + graph.members[part].size
            for (target in graph.below[part]) tops[target] = maxOf(tops[target], bottom)
        }
        for (part in graph.order) {
            if (graph.incoming[part] == 0 && graph.below[part].isNotEmpty()) {
                val nearest = graph.below[part].minOf { tops[it] }
                tops[part] = maxOf(tops[part], nearest - graph.members[part].size)
            }
        }
        return tops
    }
}
