package io.github.krosstack.kscope.diagram.flow.walk.layout

internal class FlowLayers(keys: List<String>, edges: List<Pair<String, String>>) {
    private val groups = FlowComponents(keys, edges).groups()
    private val groupOf = groups.withIndex().flatMap { (index, group) -> group.map { it to index } }.toMap()
    private val incoming = edges.map { groupOf.getValue(it.first) to groupOf.getValue(it.second) }
        .filter { it.first != it.second }.distinct().groupBy({ it.second }, { it.first })

    fun layers(): Map<String, Int> {
        val pending = groups.indices.toMutableSet()
        val ends = mutableMapOf<Int, Int>()
        val placed = linkedMapOf<String, Int>()
        while (pending.isNotEmpty()) {
            val ready = pending.first { key -> incoming[key].orEmpty().none { it in pending } }
            val base = incoming[ready].orEmpty().maxOfOrNull { ends.getValue(it) }?.plus(1) ?: 0
            groups[ready].forEachIndexed { index, key -> placed[key] = base + index }
            ends[ready] = base + groups[ready].size - 1
            pending.remove(ready)
        }
        return placed
    }
}
