package io.github.krosstack.kscope.diagram.emit.flow

import io.github.krosstack.kscope.diagram.flow.Flow
import io.github.krosstack.kscope.diagram.flow.FlowOrderStep
import io.github.krosstack.kscope.diagram.flow.FlowStepKind
import io.github.krosstack.kscope.diagram.flow.sequence.FlowSequence
import io.github.krosstack.kscope.diagram.flow.sequence.SequenceStep

/** Reads a [Flow] as a sequence: who calls whom in the order of the walk, with the words of each message. */
public object SequenceReading {
    /** The participants, steps and notes of [flow], with the same words the command prints. */
    public fun read(flow: Flow): FlowSequence {
        val participants = SequenceParticipants(flow)
        return FlowSequence(
            title = FlowReading.title(flow, "Sequence"),
            participants = participants.participants(),
            steps = flow.order.map { step(flow, participants, it) },
            notes = FlowReading.counts(flow),
        )
    }

    private fun step(flow: Flow, participants: SequenceParticipants, step: FlowOrderStep): SequenceStep {
        val from = participants.of(step.from)
        val target = step.to
        if (target == null) {
            return SequenceStep(note = "leaves the project: ${FlowReading.outside(step.outside)}", beside = from)
        }
        val kind = checkNotNull(step.how)
        val name = FlowReading.name(flow.boxes.single { it.key == target })
        return SequenceStep(
            from = from,
            to = participants.of(target),
            text = text(kind, name),
            kind = kind,
            isDashed = FlowWords.isDotted(kind),
            box = target,
        )
    }

    private fun text(kind: FlowStepKind, name: String): String = when (kind) {
        FlowStepKind.CALLS, FlowStepKind.PASSES, FlowStepKind.READS -> name

        FlowStepKind.IMPLEMENTED -> FlowWords.of(kind)

        FlowStepKind.NATIVE,
        FlowStepKind.SERVES,
        FlowStepKind.LOADS,
        FlowStepKind.GENERATES,
        FlowStepKind.FROM,
        FlowStepKind.QUERIES,
        -> "${FlowWords.of(kind)} $name"
    }
}
