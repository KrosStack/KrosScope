package io.github.krosstack.kscope.diagram.emit.flow

import io.github.krosstack.kscope.diagram.flow.Flow
import io.github.krosstack.kscope.diagram.flow.sequence.SequenceStep
import kotlinx.serialization.json.JsonPrimitive

public object SequenceMermaid {
    public fun render(flow: Flow): String = buildString {
        val sequence = SequenceReading.read(flow)
        append("---\ntitle: ${JsonPrimitive(sequence.title)}\n---\n")
        appendLine("sequenceDiagram")
        sequence.participants.forEach { appendLine("  participant ${it.key} as ${it.label.sequenceEscape()}") }
        sequence.steps.forEach { appendLine("  ${message(it)}") }
        (FlowKey.sequence(flow) + sequence.notes).forEach { appendLine("%% ${it.sequenceEscape()}") }
    }

    private fun message(step: SequenceStep): String = if (step.note != null) {
        "Note right of ${step.beside}: ${step.note.sequenceEscape()}"
    } else {
        val arrow = if (step.isDashed) "-->>" else "->>"
        "${step.from}$arrow${step.to}: ${checkNotNull(step.text).sequenceEscape()}"
    }
}

private fun String.sequenceEscape(): String = map { character ->
    when {
        character.isISOControl() -> " "
        character in "\"&<>|#`\\;" -> "#${character.code};"
        else -> character.toString()
    }
}.joinToString("")
