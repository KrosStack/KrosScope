package io.github.krosstack.kscope.diagram.emit.flow

import io.github.krosstack.kscope.diagram.flow.Flow
import io.github.krosstack.kscope.diagram.flow.FlowBox
import io.github.krosstack.kscope.diagram.flow.sequence.SequenceParticipant

/**
 * Groups declarations by stable home identity and band. Equal labels add the first available qualifier
 * whose values differ within their group, then regroup and repeat, retaining every earlier addition.
 * Types start with their simple name and try band, enclosing types, package, then repository. Files with
 * one flow declaration start with its name and suffix and try band, file name, folder, then repository;
 * files with several declarations start with their file name and try band, folder, then repository.
 * Other homes keep their label and try band, then repository. All qualifiers come from walk facts,
 * never display-string parsing. Participant identity is band plus home. If no remaining qualifier differs,
 * members after the first are numbered in first-appearance order, skipping labels anywhere in the sequence:
 * Fake, Fake (2), Fake (3). Numbers share any existing parentheses, as in Fake (:core:data, 2).
 * All labels are regrouped after numbering too. Termination follows because qualifiers can only be added
 * finitely many times, and numbering removes duplicates without creating any. Each number search ends:
 * finitely many labels are occupied, while Long supplies more candidates than a list can contain.
 */
internal class SequenceParticipants(private val flow: Flow) {
    private val boxes = flow.boxes.associateBy { it.key }
    private val homes = orderedBoxes().map { identity(it) }.distinct()
    private val labels = homes.associateWith { home ->
        SequenceParticipantLabel(flow.bands[home.first], boxes.values.filter { identity(it) == home })
    }

    init {
        disambiguate()
    }

    fun of(key: String): String = "p${homes.indexOf(identity(boxes.getValue(key)))}"

    fun participants(): List<SequenceParticipant> = homes.mapIndexed { index, home ->
        val box = boxes.values.first { identity(it) == home }
        SequenceParticipant("p$index", labels.getValue(home).text(), home.first, box.homeKey, box.homeKind)
    }

    private fun disambiguate() {
        var groups = duplicateLabels()
        while (groups.isNotEmpty()) {
            groups.forEach { qualify(it) }
            groups = duplicateLabels()
        }
    }

    private fun duplicateLabels(): List<List<SequenceParticipantLabel>> =
        labels.values.groupBy { it.text() }.values.filter { it.size > 1 }

    private fun qualify(group: List<SequenceParticipantLabel>) {
        val qualifier = SequenceParticipantLabel.Qualifier.entries.firstOrNull { part ->
            group.any { it.canAdd(part) } && group.map { it.value(part) }.distinct().size > 1
        }
        if (qualifier == null) {
            number(group)
        } else {
            group.forEach { it.add(qualifier) }
        }
    }

    private fun number(group: List<SequenceParticipantLabel>) {
        val occupied = labels.values.map { it.text() }.toMutableSet()
        var occurrence = 2L
        group.drop(1).forEach { label ->
            do {
                label.number(occurrence++)
            } while (!occupied.add(label.text()))
        }
    }

    private fun orderedBoxes(): List<FlowBox> = flow.order.flatMap { step ->
        listOfNotNull(boxes[step.from], step.to?.let { boxes[it] })
    }.ifEmpty { listOf(boxes.getValue(flow.root)) }

    private fun identity(box: FlowBox): Pair<Int, String> = box.band to (box.homeKey ?: box.key)
}
