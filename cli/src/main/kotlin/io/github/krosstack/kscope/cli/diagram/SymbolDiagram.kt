package io.github.krosstack.kscope.cli.diagram

import com.github.ajalt.clikt.core.CliktCommand
import com.github.ajalt.clikt.core.UsageError
import io.github.krosstack.kscope.cli.NodeAnswer
import io.github.krosstack.kscope.cli.OutputFormat
import io.github.krosstack.kscope.cli.ResolvedOptions
import io.github.krosstack.kscope.cli.answerAbout
import io.github.krosstack.kscope.cli.guarded
import io.github.krosstack.kscope.cli.lookup.askedFrom
import io.github.krosstack.kscope.cli.lookup.choiceValues
import io.github.krosstack.kscope.cli.lookup.fromFolder
import io.github.krosstack.kscope.cli.lookup.parentIndex
import io.github.krosstack.kscope.cli.noteChoice
import io.github.krosstack.kscope.cli.output.echoResult
import io.github.krosstack.kscope.cli.reportAmbiguity
import io.github.krosstack.kscope.cli.useService
import io.github.krosstack.kscope.cli.withProgress
import io.github.krosstack.kscope.diagram.DiagramKind
import io.github.krosstack.kscope.diagram.flow.FlowKind
import io.github.krosstack.kscope.diagram.flow.FlowRequest
import io.github.krosstack.kscope.diagram.flow.FlowResult
import io.github.krosstack.kscope.diagram.flow.flowKind
import io.github.krosstack.kscope.model.SymbolId
import io.github.krosstack.kscope.service.KrosScope
import io.github.krosstack.kscope.service.NodeResolution
import io.github.krosstack.kscope.service.OpenOptions
import io.github.krosstack.kscope.service.ScanLevel
import io.github.krosstack.kscope.service.ServiceJson
import io.github.krosstack.kscope.service.diagram.flow
import io.github.krosstack.kscope.service.resolveNode

internal class SymbolDiagram(
    private val request: FlowRequest,
    private val characters: Int,
    private val form: DiagramForm,
) {
    fun requireSequence(command: CliktCommand, options: ResolvedOptions) {
        if (form != DiagramForm.SEQUENCE) return
        command.guarded {
            // Only the actual query should print the index-level note, including when a server answers.
            command.useService(options.copy(format = OutputFormat.JSON)) { service ->
                val resolution = service.resolveNode(options.fromFolder(request.symbol), options.askedFrom())
                val id = resolution.candidates.singleOrNull()
                val symbol = id?.let { service.graph().symbol(SymbolId(it)) }
                if (symbol != null && flowKind(symbol) == FlowKind.TYPE) throw UsageError(TYPE_SEQUENCE)
            }
        }
    }

    fun run(command: CliktCommand, options: ResolvedOptions, format: DiagramFormat) {
        val answer = command.guarded {
            withProgress(options) { listener ->
                command.useService(options, OpenOptions(progress = listener)) { service ->
                    val target = options.fromFolder(request.symbol)
                    val resolved = service.answerAbout(target, options) { id ->
                        read(service, request.copy(symbol = id))
                    }
                    resolveAmbiguity(resolved, service, options)
                }
            }
        }
        command.noteChoice(answer, request.symbol, options)
        when (answer) {
            is NodeAnswer.Ambiguous -> command.reportAmbiguity(answer, options)
            is NodeAnswer.Found -> show(command, answer, options, format)
        }
    }

    private fun read(service: KrosScope, request: FlowRequest): FlowResult =
        FlowBudget(characters, form).read(request) { service.flow(it) }

    private fun resolveAmbiguity(
        answer: NodeAnswer<FlowResult>,
        service: KrosScope,
        options: ResolvedOptions,
    ): NodeAnswer<FlowResult> = if (answer is NodeAnswer.Found && answer.value is FlowResult.Ambiguous) {
        val result = answer.value
        val candidates = result.candidates.map { it.id.value }
        NodeAnswer.Ambiguous(
            NodeResolution(result.node, candidates),
            answer.level,
            service.choiceValues(candidates, options),
        )
    } else {
        answer
    }

    private fun show(
        command: CliktCommand,
        answer: NodeAnswer.Found<FlowResult>,
        options: ResolvedOptions,
        format: DiagramFormat,
    ) {
        val rendered = when (val result = answer.value) {
            is FlowResult.Built -> format.render(result.flow, form, answer.level, options.parentIndex())
            is FlowResult.NotFound -> notFound(result, answer.level, options)
            is FlowResult.NotSupported -> throw UsageError(DiagramMessages.notSupported(result.symbol))
            is FlowResult.Ambiguous -> error("Ambiguity must go through NodeAnswer")
        }
        command.echoResult(rendered, format.output)
    }

    private fun notFound(result: FlowResult.NotFound, level: ScanLevel?, options: ResolvedOptions): String =
        if (options.format == OutputFormat.JSON) {
            ServiceJson.encode(NodeResolution(result.node.orEmpty(), emptyList()), level, options.parentIndex())
        } else {
            DiagramMessages.notFound(DiagramKind.SYMBOL, result.node)
        }

    private companion object {
        const val TYPE_SEQUENCE =
            "--sequence is not available for a type; the level of types has a flowchart only."
    }
}
