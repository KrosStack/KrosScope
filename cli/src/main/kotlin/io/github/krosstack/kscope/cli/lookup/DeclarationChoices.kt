package io.github.krosstack.kscope.cli.lookup

import io.github.krosstack.kscope.cli.text.format.Column
import io.github.krosstack.kscope.cli.text.format.Table
import io.github.krosstack.kscope.service.NodeResolution
import io.github.krosstack.kscope.service.WorkspacePathException

/**
 * The first of [typed] that the command line hands to the command as it is typed and that, once [convert] has made of
 * it what the command resolves, leads to [id] and to nothing else; [id] itself when none does.
 */
internal fun declarationValue(
    id: String,
    typed: List<String>,
    convert: (String) -> String,
    resolve: (String) -> NodeResolution,
): String = typed.firstOrNull { it.passesParserUnchanged() && leadsOnlyTo(id, convert(it), resolve) } ?: id

/**
 * Whether the argument parser takes [this] as the node argument it is: a leading `@` names a file of arguments and a
 * leading `-` an option. Quoting the value in a suggested command does not change that, so the value must not be one.
 */
internal fun String.passesParserUnchanged(): Boolean = !startsWith("@") && !startsWith("-")

private fun leadsOnlyTo(id: String, argument: String, resolve: (String) -> NodeResolution): Boolean = try {
    resolve(argument).candidates == listOf(id)
} catch (_: WorkspacePathException) {
    false
}

/** The table of candidates; the value column is never shortened, because a shortened value cannot be passed. */
internal fun declarationTable(candidates: List<Pair<String, String>>): Table {
    val table = Table(listOf(Column("name"), Column("pass this to choose it")))
    candidates.forEach { (name, value) -> table.row(name, value) }
    return table
}
