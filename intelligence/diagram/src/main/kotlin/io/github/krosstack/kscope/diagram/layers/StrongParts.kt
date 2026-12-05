package io.github.krosstack.kscope.diagram.layers

internal object StrongParts {
    internal fun of(graph: LayerGraph): List<List<Int>> {
        val finished = finishNodes(graph.successors)
        val visited = BooleanArray(graph.nodes.size)
        val parts = mutableListOf<List<Int>>()
        for (node in finished.asReversed()) {
            if (!visited[node]) parts.add(collectPart(node, graph.predecessors, visited).sorted())
        }
        return parts.sortedBy { it.first() }
    }

    private fun finishNodes(successors: List<List<Int>>): List<Int> {
        val visited = BooleanArray(successors.size)
        val finished = mutableListOf<Int>()
        for (node in successors.indices) {
            if (!visited[node]) finishFrom(node, successors, visited, finished)
        }
        return finished
    }

    private fun finishFrom(
        start: Int,
        successors: List<List<Int>>,
        visited: BooleanArray,
        finished: MutableList<Int>,
    ) {
        val stack = ArrayDeque<Int>()
        val offsets = mutableMapOf<Int, Int>()
        stack.addLast(start)
        visited[start] = true
        while (stack.isNotEmpty()) {
            val node = stack.last()
            val offset = offsets[node] ?: 0
            if (offset == successors[node].size) {
                finished.add(stack.removeLast())
            } else {
                offsets[node] = offset + 1
                val next = successors[node][offset]
                if (!visited[next]) {
                    visited[next] = true
                    stack.addLast(next)
                }
            }
        }
    }

    private fun collectPart(start: Int, predecessors: List<List<Int>>, visited: BooleanArray): List<Int> {
        val stack = ArrayDeque<Int>()
        val members = mutableListOf<Int>()
        stack.addLast(start)
        visited[start] = true
        while (stack.isNotEmpty()) {
            val node = stack.removeLast()
            members.add(node)
            for (next in predecessors[node]) {
                if (!visited[next]) {
                    visited[next] = true
                    stack.addLast(next)
                }
            }
        }
        return members
    }
}
