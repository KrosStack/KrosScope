package io.github.krosstack.kscope.diagram.emit.structure

import io.github.krosstack.kscope.diagram.ReasonNode
import io.github.krosstack.kscope.diagram.relation.relationCount

internal fun counted(count: Int, unit: String, sentence: String = ""): String {
    val original = relationCount(count, unit)
    val phrase = when {
        count == 1 -> original
        unit.endsWith("y") -> original.dropLast(2) + "ies"
        unit == "box" -> original.dropLast(1) + "es"
        else -> original
    }
    val words = verbForms.entries.fold(sentence) { text, (token, forms) ->
        text.replace(token, if (count == 1) forms.first else forms.second)
    }
    return phrase + if (words.isEmpty()) "" else " $words"
}

internal fun ReasonNode.structureLabel(): String =
    "could not be resolved: $reason (${counted(count, "dependency").substringBefore(' ')})"

internal fun String.commentLine(): String = replace(Regex("\\R"), " ")

private val verbForms = mapOf(
    "{is}" to ("is" to "are"),
    "{follows}" to ("follows" to "follow"),
    "{has}" to ("has" to "have"),
    "{them}" to ("it" to "them"),
)
