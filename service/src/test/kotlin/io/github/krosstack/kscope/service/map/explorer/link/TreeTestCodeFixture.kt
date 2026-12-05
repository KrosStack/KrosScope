package io.github.krosstack.kscope.service.map.explorer.link

import io.github.krosstack.kscope.model.BuildRootId
import io.github.krosstack.kscope.model.ModuleId
import io.github.krosstack.kscope.model.NodeRef
import io.github.krosstack.kscope.model.RepoPath
import io.github.krosstack.kscope.model.Repository
import io.github.krosstack.kscope.model.RepositoryId
import io.github.krosstack.kscope.model.Scope
import io.github.krosstack.kscope.model.SourceSet
import io.github.krosstack.kscope.model.Symbol
import io.github.krosstack.kscope.model.SymbolDescriptor
import io.github.krosstack.kscope.model.SymbolFlag
import io.github.krosstack.kscope.model.SymbolIdentity
import io.github.krosstack.kscope.service.map.WorkspaceMap
import io.github.krosstack.kscope.service.map.WorkspaceMapBuilder
import io.github.krosstack.kscope.service.map.artifactAt
import io.github.krosstack.kscope.service.map.edge
import io.github.krosstack.kscope.service.map.moduleOf
import io.github.krosstack.kscope.service.map.sampleFacts
import io.github.krosstack.kscope.service.map.sourceSetOf
import io.github.krosstack.kscope.service.map.structureOf
import io.github.krosstack.kscope.service.map.symbolOf

internal class TreeTestCodeFixture {
    private val clients = moduleOf(":clients:app", "clients/app")
    private val target = moduleOf(":targets:one", "targets/one").copy(
        id = ModuleId("other//:targets:one"),
        buildRoot = BuildRootId("other//"),
    )
    private val clientSources = sourceSetOf(clients, "main")
    private val targetSources = sourceSetOf(target, "main")
    private val normal = symbol(clientSources, "normal")
    private val check = symbol(clientSources, "check").copy(flags = setOf(SymbolFlag.TEST))
    private val selected = symbol(targetSources, "target")

    fun map(callers: Set<String>): WorkspaceMap {
        val structure = structureOf(listOf(clients, target), listOf(clientSources, targetSources))
        val other = RepositoryId("other")
        val symbols = listOf(normal, check, selected)
        val facts = sampleFacts().copy(
            structure = structure.copy(
                repositories = structure.repositories + Repository(other, "Other", null, null, RepoPath("other")),
                buildRoots = structure.buildRoots + structure.buildRoots.single().copy(
                    id = target.buildRoot,
                    repository = other,
                ),
            ),
            artifacts = symbols.map { symbol ->
                val location = checkNotNull(symbol.declaration)
                val sourceSet = if (symbol == selected) targetSources else clientSources
                artifactAt(location.artifact.path.value, sourceSet).copy(ref = location.artifact)
            }.distinctBy { it.ref },
            symbols = symbols,
            relationships = listOf(normal, check).filter { it.name in callers }.map {
                edge(NodeRef.OfSymbol(it.id), NodeRef.OfSymbol(selected.id))
            },
        )
        return WorkspaceMapBuilder(facts).build()
    }

    fun selections(map: WorkspaceMap): List<String> = listOf(
        "f:other//targets/one/main/Users.kt",
        "m:other//:targets:one",
        map.explorer.tree.nodes.values.single { it.kind == "group" && it.label == "targets" }.id,
        "r:other",
    )

    private fun symbol(sourceSet: SourceSet, name: String): Symbol {
        val id = SymbolIdentity.workspace(
            sourceSet.module,
            sourceSet.name,
            SymbolDescriptor().namespace("sample").method(name),
        ).toSymbolId()
        val directory = if (sourceSet == clientSources) clients.directory.value else target.directory.value
        val symbol = symbolOf(id.value, "$directory/main/Users.kt").copy(name = name, scope = Scope(sourceSet.id))
        val location = checkNotNull(symbol.declaration)
        val repository = if (sourceSet == clientSources) RepositoryId("repo") else RepositoryId("other")
        return symbol.copy(declaration = location.copy(artifact = location.artifact.copy(repository = repository)))
    }
}
