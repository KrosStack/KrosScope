package io.github.krosstack.kscope.diagram.flow.walk

import io.github.krosstack.kscope.diagram.flow.FlowBand
import io.github.krosstack.kscope.diagram.flow.FlowBox
import io.github.krosstack.kscope.diagram.flow.flowKind
import io.github.krosstack.kscope.model.Symbol
import io.github.krosstack.kscope.model.SymbolId

internal class WalkBox(
    val declaration: Symbol,
    val band: FlowBand,
    var box: FlowBox,
    var sourceDeclarations: Set<SymbolId> = setOf(declaration.id),
) {
    var steps: DeclarationSteps? = null
    var outsidePosition: StepPosition? = null
    var isExpanded: Boolean = false
    var canFollow: Boolean = box.isSelected
    var isOnlyPassedOn: Boolean = !box.isSelected
    var distance: Int? = box.depth.takeIf { it >= 0 }

    init {
        requireNotNull(flowKind(declaration)) { "Every flow box must offer a flow" }
    }
}
