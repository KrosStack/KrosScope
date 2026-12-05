package io.github.krosstack.kscope.diagram.flow.walk.state

import io.github.krosstack.kscope.diagram.flow.walk.WalkGraph

internal sealed interface StateSearch {
    data object Unsearched : StateSearch

    data object Unrelated : StateSearch

    data class Related(val candidates: List<StateCandidate>, val graph: WalkGraph, val keep: Set<String>) : StateSearch
}
