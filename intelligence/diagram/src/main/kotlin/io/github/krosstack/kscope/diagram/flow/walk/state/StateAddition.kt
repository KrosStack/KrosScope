package io.github.krosstack.kscope.diagram.flow.walk.state

import io.github.krosstack.kscope.diagram.flow.walk.WalkArrow
import io.github.krosstack.kscope.diagram.flow.walk.WalkBox

internal data class StateAddition(
    val boxes: List<WalkBox> = emptyList(),
    val arrows: List<WalkArrow> = emptyList(),
    val properties: Int = 0,
    val notDrawn: Int = 0,
    val notSearched: Int = 0,
)
