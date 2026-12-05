package io.github.krosstack.kscope.cli

import com.github.ajalt.clikt.core.CliktCommand
import com.github.ajalt.clikt.core.ProgramResult
import io.github.krosstack.kscope.cli.lookup.IndexNotes
import io.github.krosstack.kscope.cli.lookup.askedFrom
import io.github.krosstack.kscope.cli.lookup.choiceValues
import io.github.krosstack.kscope.cli.lookup.declarationTable
import io.github.krosstack.kscope.cli.lookup.parentIndex
import io.github.krosstack.kscope.cli.output.echoResult
import io.github.krosstack.kscope.cli.text.format.NodeLabels
import io.github.krosstack.kscope.model.SymbolId
import io.github.krosstack.kscope.model.WorkspaceLocations
import io.github.krosstack.kscope.service.KrosScope
import io.github.krosstack.kscope.service.NodeResolution
import io.github.krosstack.kscope.service.ScanLevel
import io.github.krosstack.kscope.service.ServiceJson
import io.github.krosstack.kscope.service.indexLevel
import io.github.krosstack.kscope.service.lookup.SearchOrigin
import io.github.krosstack.kscope.service.resolveNode
import io.github.krosstack.kscope.service.workspaceLocations

/** What a command that names a node got back: the answer, or the several nodes that the name could mean. */
internal sealed interface NodeAnswer<out T> {
    class Found<T>(
        val value: T,
        val locations: WorkspaceLocations,
        val level: ScanLevel?,
        val chosenIn: String? = null,
    ) : NodeAnswer<T>

    class Ambiguous(val resolution: NodeResolution, val level: ScanLevel?, val values: Map<String, String>) :
        NodeAnswer<Nothing>
}

/** Resolves [query] to one node and asks [ask] about it; several candidates are returned for the caller to report. */
internal fun <T> KrosScope.answerAbout(query: String, options: ResolvedOptions, ask: (String) -> T): NodeAnswer<T> {
    requireIndex()
    return answerAbout(resolveNode(query, options.askedFrom()), options, ask)
}

internal fun <T> KrosScope.answerAbout(
    resolution: NodeResolution,
    options: ResolvedOptions,
    ask: (String) -> T,
): NodeAnswer<T> = if (resolution.candidates.size > 1) {
    NodeAnswer.Ambiguous(
        resolution,
        indexLevel(),
        choiceValues(resolution.candidates, options),
    )
} else {
    val answer = ask(resolution.candidates.single())
    NodeAnswer.Found(answer, workspaceLocations(), indexLevel(), resolution.chosenIn)
}

internal fun CliktCommand.noteChoice(answer: NodeAnswer<*>, name: String, options: ResolvedOptions) {
    val repository = (answer as? NodeAnswer.Found)?.chosenIn ?: return
    echo(IndexNotes.chosen(name, repository, options.workspace), err = true)
}

/** Prints the candidates of an ambiguous name and ends the command with the usage exit code. */
internal fun CliktCommand.reportAmbiguity(
    ambiguous: NodeAnswer.Ambiguous,
    options: ResolvedOptions,
    origin: SearchOrigin = SearchOrigin(),
): Nothing {
    val resolution = ambiguous.resolution
    if (options.format == OutputFormat.JSON) {
        val index = options.parentIndex()
        echoResult(ServiceJson.encode(resolution, ambiguous.level, index, search = origin), options.format)
    } else {
        echo(ambiguityText(ambiguous))
    }
    throw ProgramResult(ExitCodes.USAGE)
}

private fun ambiguityText(ambiguous: NodeAnswer.Ambiguous): String {
    val resolution = ambiguous.resolution
    val candidates = resolution.candidates.map { NodeLabels.symbol(SymbolId(it)) to ambiguous.values.getValue(it) }
    val table = declarationTable(candidates)
    val closing = if (ambiguous.values.any { (id, value) -> id == value }) {
        "Run the command again with one of these values, or with path:line to pick by location."
    } else {
        "Run the command again with one of these values."
    }
    return (
        listOf("\"${resolution.requested}\" is ambiguous: ${resolution.candidates.size} declarations match.") +
            table.render() +
            closing
        ).joinToString("\n")
}
