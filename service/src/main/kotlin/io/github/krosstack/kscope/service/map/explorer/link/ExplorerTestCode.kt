package io.github.krosstack.kscope.service.map.explorer.link

import io.github.krosstack.kscope.diagram.dependency.isTestCode
import io.github.krosstack.kscope.model.ArtifactRef
import io.github.krosstack.kscope.model.NodeRef
import io.github.krosstack.kscope.model.SourceSetId
import io.github.krosstack.kscope.model.Symbol
import io.github.krosstack.kscope.model.SymbolFlag
import io.github.krosstack.kscope.service.map.explorer.ExplorerIndex

internal class ExplorerTestCode(private val index: ExplorerIndex) {
    private val sourceSets = index.data.facts?.structure?.sourceSets.orEmpty().associateBy { it.id }
    private val artifacts = index.data.facts?.artifacts.orEmpty().associate { it.ref to it.sourceSet }
    private val declarationsByArtifact by lazy {
        index.declarations.all.map { it.symbol }.groupBy { it.declaration?.artifact }
    }

    fun isTest(symbol: Symbol, sourceSet: SourceSetId? = null): Boolean = SymbolFlag.TEST in symbol.flags ||
        isTest(sourceSet) || isTest(symbol.scope.sourceSet ?: symbol.declaration?.artifact?.let(artifacts::get))

    fun isTest(ref: NodeRef, sourceSet: SourceSetId?): Boolean = when (ref) {
        is NodeRef.OfSymbol -> index.declarations.byId[ref.id.value]?.symbol?.let { isTest(it, sourceSet) }
            ?: isTest(sourceSet)

        is NodeRef.OfArtifact -> isTestFile(ref.ref, sourceSet)

        is NodeRef.OfSourceSet -> isTest(sourceSet ?: ref.id)

        is NodeRef.OfModule, is NodeRef.OfExternal -> isTest(sourceSet)
    }

    private fun isTestFile(ref: ArtifactRef, sourceSet: SourceSetId?): Boolean {
        val declarations = declarationsByArtifact[ref].orEmpty()
        return isTest(sourceSet ?: artifacts[ref]) || (declarations.isNotEmpty() && declarations.all { isTest(it) })
    }

    private fun isTest(sourceSet: SourceSetId?): Boolean = sourceSets[sourceSet]?.role?.isTestCode() == true
}
