package io.github.krosstack.kscope.diagram.build

import io.github.krosstack.kscope.diagram.DiagramKind
import io.github.krosstack.kscope.diagram.DiagramNode
import io.github.krosstack.kscope.model.NodeRef
import io.github.krosstack.kscope.model.ParsedSymbolId
import io.github.krosstack.kscope.spi.graph.GraphReader

internal class StructureIndex(private val reader: GraphReader, val kind: DiagramKind) {
    val structure = reader.structure()
    val repositories = structure.repositories.sortedWith(compareBy({ it.name }, { it.id.value }))
    val modules = structure.modules.sortedWith(compareBy({ it.path }, { it.id.value }))
    private val roots = structure.buildRoots.associateBy { it.id }
    private val sourceSets = structure.sourceSets.associateBy { it.id }
    private val moduleRepositories = modules.associate { it.id.value to roots[it.buildRoot]?.repository?.value }
    val names = if (kind == DiagramKind.COMPONENTS) {
        repositories.map { it.id.value to it.name }
    } else {
        modules.map { it.id.value to it.path }
    }
    val ids = names.mapIndexed { index, name -> name.first to "n${index + 1}" }.toMap()
    val nodes = names.map { (key, name) ->
        DiagramNode(ids.getValue(key), name, if (kind == DiagramKind.MODULES) "module" else "repository", null)
    }

    fun owner(node: NodeRef): String? = if (kind == DiagramKind.MODULES) moduleOf(node) else repositoryOf(node)

    fun repositoryOfModule(key: String): String? = moduleRepositories[key]

    private fun moduleOf(node: NodeRef): String? = (node as? NodeRef.OfModule)?.id?.value
        ?: ((node as? NodeRef.OfSymbol)?.id?.identity() as? ParsedSymbolId.Valid)?.identity?.unit

    private fun repositoryOf(node: NodeRef): String? = when (node) {
        is NodeRef.OfModule -> moduleRepositories[node.id.value]

        is NodeRef.OfSourceSet -> sourceSets[node.id]?.module?.value
            ?.let { moduleRepositories[it] }

        is NodeRef.OfArtifact -> node.ref.repository.value

        is NodeRef.OfSymbol -> reader.symbol(node.id)?.declaration?.artifact?.repository?.value
            ?: moduleRepositories[moduleOf(node)]

        is NodeRef.OfExternal -> null
    }
}
