package io.github.krosstack.kscope.cli.text.card

/** One link of a unit to another node: how they are related and what the other node is. */
internal data class UnitLink(val relation: String, val node: String)
