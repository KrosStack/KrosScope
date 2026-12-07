package io.github.krosstack.kscope.diagram.flow.walk.layout

internal class FlowComponents(private val keys: List<String>, edges: List<Pair<String, String>>) {
    private val positions = keys.withIndex().associate { it.value to it.index }
    private val outgoing = edges.groupBy({ it.first }, { it.second }).mapValues { (_, targets) ->
        targets.distinct().sortedBy { positions.getValue(it) }
    }
    private val incoming = edges.groupBy({ it.second }, { it.first }).mapValues { (_, sources) ->
        sources.distinct().sortedBy { positions.getValue(it) }
    }

    fun groups(): List<List<String>> {
        val visited = mutableSetOf<String>()
        val finished = mutableListOf<String>()
        keys.forEach { finish(it, visited, finished) }
        val components = mutableMapOf<String, Int>()
        for (root in finished.asReversed()) {
            if (root in components) continue
            val component = components.size
            val pending = ArrayDeque(listOf(root))
            while (pending.isNotEmpty()) {
                val node = pending.removeLast()
                if (node in components) continue
                components[node] = component
                pending.addAll(incoming[node].orEmpty())
            }
        }
        return keys.groupBy { components.getValue(it) }.values.toList()
    }

    private fun finish(root: String, visited: MutableSet<String>, finished: MutableList<String>) {
        if (!visited.add(root)) return
        val pending = ArrayDeque(listOf(root to outgoing[root].orEmpty().iterator()))
        while (pending.isNotEmpty()) {
            val (node, neighbors) = pending.last()
            if (neighbors.hasNext()) {
                val next = neighbors.next()
                if (visited.add(next)) pending.addLast(next to outgoing[next].orEmpty().iterator())
            } else {
                pending.removeLast()
                finished.add(node)
            }
        }
    }
}
