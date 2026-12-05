package io.github.krosstack.kscope.diagram.flow.walk

import io.github.krosstack.kscope.diagram.flow.FlowStepKind
import io.github.krosstack.kscope.model.SourceLocation

internal data class StepPosition(
    val phase: StepPhase,
    val line: Int = 0,
    val column: Int = 0,
    val kind: Int = 0,
    val target: String = "",
) : Comparable<StepPosition> {
    override fun compareTo(other: StepPosition): Int =
        compareValuesBy(this, other, { it.phase }, { it.line }, { it.column }, { it.kind }, { it.target })

    companion object {
        fun at(site: SourceLocation?, how: FlowStepKind, target: String): StepPosition = when {
            how == FlowStepKind.FROM -> StepPosition(StepPhase.GENERATED, target = target)

            how == FlowStepKind.IMPLEMENTED -> StepPosition(StepPhase.IMPLEMENTATION, target = target)

            site != null -> StepPosition(
                StepPhase.SITED,
                site.range.startLine,
                site.range.startColumn,
                how.ordinal,
                target,
            )

            else -> StepPosition(StepPhase.UNSITED, kind = how.ordinal, target = target)
        }
    }
}
