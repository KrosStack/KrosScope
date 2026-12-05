package io.github.krosstack.kscope.diagram.flow.walk

import io.github.krosstack.kscope.diagram.flow.FlowBand
import io.github.krosstack.kscope.model.ModuleId
import io.github.krosstack.kscope.model.ParsedSymbolId
import io.github.krosstack.kscope.model.SourceSetId
import io.github.krosstack.kscope.model.SourceSetRole
import io.github.krosstack.kscope.model.Symbol
import io.github.krosstack.kscope.model.SymbolId

internal class FlowPlaces(reader: FlowReader) {
    private val structure = reader.structure()
    private val modules = structure.modules.associateBy { it.id }
    private val roots = structure.buildRoots.associateBy { it.id }
    private val repositories = structure.repositories.associateBy { it.id }
    private val sourceSets = structure.sourceSets.associateBy { it.id }

    fun module(symbol: Symbol): ModuleId? {
        val identity = (symbol.id.identity() as? ParsedSymbolId.Valid)?.identity
        return sourceSets[symbol.scope.sourceSet]?.module ?: identity?.unit?.let { ModuleId(it) }
    }

    fun band(symbol: Symbol): FlowBand {
        val module = modules[module(symbol)]
        val artifactRepository = module?.let { roots[it.buildRoot]?.repository }
            ?: symbol.declaration?.artifact?.repository
        val repository = repositories[artifactRepository]
        val label = label(module?.path, repository?.name)
        val key = module?.id?.value?.let { "m:$it" } ?: repository?.id?.value?.let { "r:$it" } ?: "?"
        val named = repository?.name?.takeIf { repositories.size > 1 && it != label }
        return FlowBand(key, label, named)
    }

    fun isTestSource(id: SymbolId, source: SourceSetId?): Boolean {
        val identity = (id.identity() as? ParsedSymbolId.Valid)?.identity
        val sourceSet = sourceSets[source] ?: structure.sourceSets.firstOrNull {
            it.module.value == identity?.unit && it.name == identity.sourceSet
        }
        return sourceSet?.role?.let { it != SourceSetRole.MAIN } == true
    }

    private fun label(path: String?, repository: String?): String = when (path) {
        ":", "" -> if (repositories.size == 1) "root project" else repository ?: "?"
        null -> repository ?: "?"
        else -> path
    }
}
