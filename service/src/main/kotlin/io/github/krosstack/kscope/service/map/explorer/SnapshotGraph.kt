package io.github.krosstack.kscope.service.map.explorer

import io.github.krosstack.kscope.model.Artifact
import io.github.krosstack.kscope.model.ArtifactRef
import io.github.krosstack.kscope.model.Diagnostic
import io.github.krosstack.kscope.model.NodeRef
import io.github.krosstack.kscope.model.RelationKind
import io.github.krosstack.kscope.model.Relationship
import io.github.krosstack.kscope.model.Symbol
import io.github.krosstack.kscope.model.SymbolId
import io.github.krosstack.kscope.model.SymbolicReference
import io.github.krosstack.kscope.spi.graph.CoverageReport
import io.github.krosstack.kscope.spi.graph.GraphReader
import io.github.krosstack.kscope.spi.graph.RelationshipQuery
import io.github.krosstack.kscope.spi.graph.SymbolQuery
import io.github.krosstack.kscope.spi.graph.WorkspaceStructure

/** Reads copied snapshot facts only; browser requests cannot reach the live index. */
internal class SnapshotGraph(private val index: ExplorerIndex) : GraphReader {
    private val data = index.data

    override fun symbol(id: SymbolId): Symbol? = data.index.symbols.positions[id.value]?.let { data.symbols[it] }

    override fun structure(): WorkspaceStructure = checkNotNull(data.facts).structure

    override fun artifacts(): List<Artifact> = data.facts?.artifacts.orEmpty()

    override fun artifact(ref: ArtifactRef): Artifact? = artifacts().firstOrNull { it.ref == ref }

    override fun symbols(query: SymbolQuery): List<Symbol> = data.symbols.asSequence()
        .filter { it.matches(query) }.take(query.limit).toList()

    override fun outgoing(node: NodeRef, kinds: Set<RelationKind>): List<Relationship> =
        index.snapshotLinks.outgoing(node).filter { kinds.isEmpty() || it.kind in kinds }.toList()

    override fun incoming(node: NodeRef, kinds: Set<RelationKind>): List<Relationship> =
        index.snapshotLinks.incoming(node).filter { kinds.isEmpty() || it.kind in kinds }.toList()

    override fun relationships(query: RelationshipQuery): List<Relationship> =
        (if (query.kinds.isEmpty()) data.edges.relationships.asSequence() else index.snapshotLinks.ofKinds(query.kinds))
            .filter { it.matches(query) }.take(query.limit).toList()

    override fun symbolicReferences(namespace: String?): List<SymbolicReference> = error(UNAVAILABLE_FACT)

    override fun diagnostics(): List<Diagnostic> = error(UNAVAILABLE_FACT)

    override fun coverage(): CoverageReport = error(UNAVAILABLE_FACT)

    private companion object {
        const val UNAVAILABLE_FACT = "This fact is not retained in a map snapshot."
    }
}
