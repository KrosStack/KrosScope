package io.github.krosstack.kscope.diagram.layers

import java.util.PriorityQueue

internal class PartGraph(graph: LayerGraph, internal val members: List<List<Int>>) {
    internal val owners: IntArray = indexOwners(graph.nodes.size)
    internal val below: List<List<Int>> = collectBelow(graph)
    internal val incoming: IntArray = countIncoming()
    internal val order: List<Int> = sortParts()

    private fun indexOwners(nodeCount: Int): IntArray {
        val owners = IntArray(nodeCount)
        members.forEachIndexed { part, nodes ->
            for (node in nodes) owners[node] = part
        }
        return owners
    }

    private fun collectBelow(graph: LayerGraph): List<List<Int>> {
        val targets = List(members.size) { mutableSetOf<Int>() }
        for (node in graph.nodes.indices) {
            val source = owners[node]
            for (next in graph.successors[node]) {
                val target = owners[next]
                if (source != target) targets[source].add(target)
            }
        }
        return targets.map { it.sorted() }
    }

    private fun countIncoming(): IntArray {
        val incoming = IntArray(members.size)
        for (targets in below) {
            for (target in targets) incoming[target]++
        }
        return incoming
    }

    private fun sortParts(): List<Int> {
        val remaining = incoming.copyOf()
        val ready = PriorityQueue<Int>()
        for (part in members.indices) {
            if (remaining[part] == 0) ready.add(part)
        }
        val order = mutableListOf<Int>()
        while (ready.isNotEmpty()) {
            val part = ready.remove()
            order.add(part)
            for (target in below[part]) {
                remaining[target]--
                if (remaining[target] == 0) ready.add(target)
            }
        }
        return order
    }
}
