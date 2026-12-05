package io.github.krosstack.kscope.diagram.emit.flow

import io.github.krosstack.kscope.diagram.flow.Flow
import io.github.krosstack.kscope.diagram.flow.FlowArrow
import io.github.krosstack.kscope.diagram.flow.FlowBand
import io.github.krosstack.kscope.diagram.flow.FlowBox
import io.github.krosstack.kscope.diagram.flow.FlowKind

/** The words a reader sees for a [Flow]: the command prints them and the map shows them unchanged. */
public object FlowReading {
    private const val OUTSIDE_NAMES = 4
    private const val READ_LIMIT = "the read limit ended the walk"

    /** The boxes of the walk, followed by the boxes of the returning state when it was asked for. */
    public fun boxes(flow: Flow): List<FlowBox> = flow.boxes + flow.state?.boxes.orEmpty()

    /** The arrows of the walk, followed by the arrows of the returning state when it was asked for. */
    public fun arrows(flow: Flow): List<FlowArrow> = flow.arrows + flow.state?.arrows.orEmpty()

    /** The name of a box with its parameter suffix. */
    public fun name(box: FlowBox): String = box.name + box.suffix.orEmpty()

    /** The label of a band: repository and module, as the repository, an arrow and the module. */
    public fun band(band: FlowBand): String = listOfNotNull(band.repository, band.label).joinToString(" › ")

    /** The names a box calls outside the project as one label: at most four names, then `+count`. */
    public fun outside(names: List<String>): String {
        val shown = names.take(OUTSIDE_NAMES).joinToString(", ")
        val more = (names.size - OUTSIDE_NAMES).coerceAtLeast(0)
        return shown + if (more > 0) " +$more" else ""
    }

    /**
     * The title sentence of [flow] after the [form] word ("Flow" or "Sequence"), with the cuts that ended the walk
     * when there are any.
     */
    public fun title(flow: Flow, form: String = "Flow"): String {
        val root = flow.boxes.single { it.key == flow.root }
        val subject = when (flow.kind) {
            FlowKind.DECLARATION -> qualifiedName(root)
            FlowKind.TYPE -> "the class ${name(root)}"
        }
        val calls = boxes(flow).sumOf { it.moreCalls }
        val cuts = buildList {
            if (calls > 0) add("${FlowCount.CALL.of(calls)} not drawn")
            if (flow.counts.moreStarters > 0) add("${FlowCount.STARTER.of(flow.counts.moreStarters)} not drawn")
            if (flow.counts.isCutByReadLimit) add(READ_LIMIT)
        }
        val ending = if (cuts.isEmpty()) "" else ": ${FlowCount.BOX.of(boxes(flow).size)}, ${cuts.joinToString(", ")}"
        return "$form of $subject$ending".map { if (it.isISOControl()) ' ' else it }.joinToString("")
    }

    /** The line `+N calls` of a box that has calls not drawn, or null. */
    public fun more(box: FlowBox): String? = box.moreCalls.takeIf { it > 0 }?.let { "+${FlowCount.CALL.of(it)}" }

    /** The sentence on the test doubles of an interface box, or null when it has none. */
    public fun doubles(box: FlowBox): String? =
        box.testDoubles.takeIf { it > 0 }?.let { "${FlowCount.IMPLEMENTATION.of(it)} in test-support modules" }

    /**
     * The counted sentences that follow the picture (starters, tests, doubles, state and walk cuts), without a
     * comment marker; empty when nothing was cut.
     */
    public fun counts(flow: Flow): List<String> = buildList {
        val counts = flow.counts
        addCount(boxes(flow).sumOf { it.moreCalls }, FlowCount.CALL, " not drawn")
        addCount(counts.testStarters, FlowCount.TEST_STARTER)
        addCount(counts.moreStarters, FlowCount.STARTER, " not drawn")
        boxes(flow).filter { it.testDoubles > 0 }.forEach {
            add("${qualifiedName(it)}: ${doubles(it)}")
        }
        addCount(counts.stateNotDrawn, FlowCount.PROPERTY, " of the state not drawn")
        addCount(counts.stateNotSearched, FlowCount.PROPERTY, " of the state not searched")
        addCount(counts.members - counts.membersWalked, FlowCount.MEMBER, " not walked")
        if (counts.isCutByReadLimit) add(READ_LIMIT)
    }

    private fun qualifiedName(box: FlowBox): String = listOfNotNull(box.home, name(box)).joinToString(".")
}

private fun MutableList<String>.addCount(count: Int, words: FlowCount, ending: String = "") {
    if (count > 0) add(words.of(count) + ending)
}
