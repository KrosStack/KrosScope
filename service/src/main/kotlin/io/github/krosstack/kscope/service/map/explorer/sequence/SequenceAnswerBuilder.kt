package io.github.krosstack.kscope.service.map.explorer.sequence

import io.github.krosstack.kscope.diagram.emit.flow.FlowReading
import io.github.krosstack.kscope.diagram.emit.flow.SequenceReading
import io.github.krosstack.kscope.diagram.flow.Flow
import io.github.krosstack.kscope.diagram.flow.FlowHomeKind
import io.github.krosstack.kscope.diagram.flow.role.Role
import io.github.krosstack.kscope.service.map.explorer.ExplorerIndex
import io.github.krosstack.kscope.service.map.explorer.link.isProject
import io.github.krosstack.kscope.service.map.explorer.link.projectHomePlace
import io.github.krosstack.kscope.service.map.explorer.link.projectPlace
import io.github.krosstack.kscope.diagram.flow.sequence.SequenceParticipant as DiagramParticipant

internal class SequenceAnswerBuilder(private val index: ExplorerIndex) {
    fun build(flow: Flow): ExplorerSequence {
        val reading = SequenceReading.read(flow)
        val boxes = flow.boxes.associateBy { it.key }
        return ExplorerSequence(
            title = reading.title,
            participants = reading.participants.map { participant(flow, it) },
            steps = reading.steps.mapIndexed { position, step ->
                val place = boxes[step.box]?.symbol?.let(index.declarations.byId::get)?.projectPlace()
                SequenceStep(
                    from = step.from,
                    to = step.to,
                    text = step.text,
                    kind = step.kind,
                    isDashed = step.isDashed,
                    node = place?.node,
                    symbol = place?.symbol,
                    note = step.note,
                    beside = step.beside,
                    outsideNames = flow.order[position].outside,
                    role = boxes[step.box]?.role,
                    icon = "library".takeIf { step.note != null },
                )
            },
            notes = reading.notes,
        )
    }

    private fun participant(flow: Flow, participant: DiagramParticipant): SequenceParticipant {
        val place = index.projectHomePlace(participant.homeKey, participant.homeKind)
        val declaration = participant.homeKey?.let(index.declarations.byId::get)?.takeIf { it.isProject() }
        val icon = homeIcon(participant.homeKind, declaration != null)
        return SequenceParticipant(
            key = participant.key,
            label = participant.label,
            band = FlowReading.band(flow.bands[participant.band]),
            node = place?.node,
            symbol = place?.symbol,
            role = declaration?.let(index.places::role) ?: Role.GENERATED.takeUnless { icon != null },
            icon = icon,
        )
    }

    private fun homeIcon(kind: FlowHomeKind?, isDeclared: Boolean): String? = when {
        kind == FlowHomeKind.FILE -> "file"
        kind == FlowHomeKind.TYPE && !isDeclared -> "library"
        else -> null
    }
}
