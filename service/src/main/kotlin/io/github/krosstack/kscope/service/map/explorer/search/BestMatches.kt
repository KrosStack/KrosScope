package io.github.krosstack.kscope.service.map.explorer.search

import java.util.PriorityQueue

internal fun <T : Any> Sequence<T>.bestMatches(limit: Int, order: Comparator<T>): List<T> {
    val best = PriorityQueue(limit, order.reversed())
    forEach { candidate ->
        best.add(candidate)
        if (best.size > limit) best.remove()
    }
    return best.sortedWith(order)
}
