package io.github.krosstack.kscope.diagram.flow.walk

import io.github.krosstack.kscope.diagram.flow.FlowResult
import io.github.krosstack.kscope.diagram.flow.flowKind
import io.github.krosstack.kscope.model.ArtifactRef
import io.github.krosstack.kscope.model.Symbol
import io.github.krosstack.kscope.model.SymbolId
import io.github.krosstack.kscope.model.WorkspaceLocations
import io.github.krosstack.kscope.spi.graph.SymbolQuery

internal class FlowSelection(private val reader: FlowReader) {
    fun candidates(node: String): List<Symbol> = listOfNotNull(reader.symbol(SymbolId(node)))
        .ifEmpty { reader.symbols(SymbolQuery(qualifiedName = node)) }
        .ifEmpty { reader.symbols(SymbolQuery(name = node)) }
        .ifEmpty { atLine(node) }
        .distinctBy { it.id }.sortedBy { it.id.value }

    fun refusal(node: String, candidates: List<Symbol>): FlowResult? = when {
        candidates.isEmpty() -> FlowResult.NotFound(node)
        candidates.size > 1 -> FlowResult.Ambiguous(node, candidates)
        flowKind(candidates.single()) == null -> FlowResult.NotSupported(candidates.single())
        else -> null
    }

    private fun atLine(node: String): List<Symbol> {
        val line = node.substringAfterLast(':').toIntOrNull()?.takeIf { it > 0 } ?: return emptyList()
        val path = node.substringBeforeLast(':').replace('\\', '/')
        val locations = WorkspaceLocations(reader.structure().repositories)
        val found = locations.artifactsNamed(path).sortedBy { it.repository.value }.flatMap { inArtifact(it, line) }
        val smallest = found.minOfOrNull { span(it) }
        return found.filter { span(it) == smallest }
    }

    private fun inArtifact(artifact: ArtifactRef, line: Int): List<Symbol> =
        reader.symbolRows(SymbolQuery(artifact = artifact, limit = Int.MAX_VALUE)).filter {
            val location = it.declaration
            location != null && location.artifact == artifact &&
                line >= location.range.startLine && (
                    line < location.range.endLine ||
                        (line == location.range.endLine && location.range.endColumn > 1)
                    )
        }.mapNotNull { reader.symbol(it.id) }

    private fun span(symbol: Symbol): Int = symbol.declaration?.range?.let { it.endLine - it.startLine } ?: 0
}
