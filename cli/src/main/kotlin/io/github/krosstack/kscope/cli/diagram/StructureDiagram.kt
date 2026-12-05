package io.github.krosstack.kscope.cli.diagram

import com.github.ajalt.clikt.core.CliktCommand
import com.github.ajalt.clikt.core.UsageError
import io.github.krosstack.kscope.cli.NodeAnswer
import io.github.krosstack.kscope.cli.OutputFormat
import io.github.krosstack.kscope.cli.ResolvedOptions
import io.github.krosstack.kscope.cli.guarded
import io.github.krosstack.kscope.cli.lookup.fromFolder
import io.github.krosstack.kscope.cli.lookup.parentIndex
import io.github.krosstack.kscope.cli.output.echoResult
import io.github.krosstack.kscope.cli.requireIndex
import io.github.krosstack.kscope.cli.useService
import io.github.krosstack.kscope.cli.withProgress
import io.github.krosstack.kscope.diagram.DiagramRequest
import io.github.krosstack.kscope.diagram.DiagramResult
import io.github.krosstack.kscope.service.NodeResolution
import io.github.krosstack.kscope.service.OpenOptions
import io.github.krosstack.kscope.service.ScanLevel
import io.github.krosstack.kscope.service.ServiceJson
import io.github.krosstack.kscope.service.diagram.diagram
import io.github.krosstack.kscope.service.indexLevel
import io.github.krosstack.kscope.service.workspaceLocations

internal class StructureDiagram(private val request: DiagramRequest) {
    fun run(command: CliktCommand, options: ResolvedOptions, format: DiagramFormat) {
        val answer = command.guarded {
            withProgress(options) { listener ->
                command.useService(options, OpenOptions(progress = listener)) { service ->
                    val target = request.node?.let(options::fromFolder)
                    service.requireIndex()
                    NodeAnswer.Found(
                        service.diagram(request.copy(node = target)),
                        service.workspaceLocations(),
                        service.indexLevel(),
                    )
                }
            }
        }
        show(command, answer, format, options)
    }

    private fun show(
        command: CliktCommand,
        answer: NodeAnswer.Found<DiagramResult>,
        format: DiagramFormat,
        options: ResolvedOptions,
    ) {
        val text = when (val result = answer.value) {
            is DiagramResult.Built -> format.render(result.diagram, answer.level, options.parentIndex())

            is DiagramResult.NotFound -> notFound(result, answer.level, options)

            is DiagramResult.BudgetTooSmall ->
                throw UsageError(DiagramMessages.tooSmall(request.characters, result.minimumCharacters))
        }
        command.echoResult(text, format.output)
    }

    private fun notFound(result: DiagramResult.NotFound, level: ScanLevel?, options: ResolvedOptions): String =
        if (options.format == OutputFormat.JSON) {
            ServiceJson.encode(NodeResolution(result.node.orEmpty(), emptyList()), level, options.parentIndex())
        } else {
            DiagramMessages.notFound(request.kind, result.node)
        }

    companion object {
        fun request(options: DiagramRequest, format: DiagramFormat): DiagramRequest =
            if (format == DiagramFormat.JSON) {
                options.copy(withTests = true, withShortcuts = true, withUnresolved = true)
            } else {
                options
            }
    }
}
