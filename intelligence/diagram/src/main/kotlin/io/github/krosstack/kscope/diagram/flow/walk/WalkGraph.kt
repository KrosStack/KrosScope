package io.github.krosstack.kscope.diagram.flow.walk

import io.github.krosstack.kscope.diagram.flow.FlowCounts
import io.github.krosstack.kscope.model.SymbolId

internal data class WalkGraph(
    val root: String,
    val boxes: List<WalkBox>,
    val arrows: List<WalkArrow>,
    val counts: FlowCounts,
    val starters: List<String> = emptyList(),
    val testStarters: Set<SymbolId> = emptySet(),
    val moreStarters: Set<SymbolId> = emptySet(),
)
