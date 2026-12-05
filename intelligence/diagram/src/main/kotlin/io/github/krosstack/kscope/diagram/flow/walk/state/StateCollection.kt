package io.github.krosstack.kscope.diagram.flow.walk.state

import io.github.krosstack.kscope.diagram.flow.walk.WalkGraph

private const val STATE_PROPERTIES = 6

internal class StateCollection(main: WalkGraph) {
    private val merge = StateMerge(main)
    private var kept = 0
    private var notDrawn = 0
    private var notSearched = 0

    fun collect(search: StateSearch) {
        when (search) {
            StateSearch.Unsearched -> notSearched++

            StateSearch.Unrelated -> Unit

            is StateSearch.Related -> if (kept < STATE_PROPERTIES) {
                merge.add(search.candidates.first(), search.graph, search.keep)
                search.candidates.drop(1).forEach { merge.addRead(it) }
                kept++
            } else {
                notDrawn++
            }
        }
    }

    fun addition(): StateAddition = StateAddition(merge.boxes, merge.edges, kept, notDrawn, notSearched)
}
