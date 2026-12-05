package io.github.krosstack.kscope.service.map.explorer.link

import io.github.krosstack.kscope.model.Artifact
import io.github.krosstack.kscope.model.Module
import io.github.krosstack.kscope.service.map.explorer.ExplorerIndex
import io.github.krosstack.kscope.service.map.explorer.declaration.ExplorerDeclaration
import io.github.krosstack.kscope.service.map.explorer.tree.ExplorerBranch

internal class DeclarationModules(index: ExplorerIndex) {
    private val modules = index.data.facts?.structure?.modules.orEmpty().associateBy { it.id }
    private val sourceSets = index.data.facts?.structure?.sourceSets.orEmpty().associateBy { it.id }
    private val artifacts = index.data.facts?.artifacts.orEmpty().associateBy { it.ref }
    private val files = artifacts.values.associateBy { "f:${it.ref.repository.value}//${it.ref.path.value}" }
    private val roots = index.data.facts?.structure?.buildRoots.orEmpty().associateBy { it.id }
    private val byDirectory = modules.values.sortedWith(
        compareByDescending<Module> { it.directory.value.length }.thenBy { it.id.value },
    )

    fun of(declaration: ExplorerDeclaration): Module? {
        val artifact = declaration.symbol.declaration?.artifact?.let(artifacts::get)
        val sourceSet = artifact?.sourceSet ?: declaration.symbol.scope.sourceSet
        return sourceSets[sourceSet]?.module?.let(modules::get) ?: artifact?.let(::of)
    }

    fun of(branch: ExplorerBranch): Module? = artifact(branch)?.let(::of)

    fun artifact(branch: ExplorerBranch): Artifact? = files[branch.id]

    fun name(module: Module): String = module.path.takeUnless {
        it == ":" && roots[module.buildRoot]?.directory?.value.isNullOrEmpty()
    } ?: "root"

    private fun of(artifact: Artifact): Module? = sourceSets[artifact.sourceSet]?.module?.let(modules::get)
        ?: byDirectory.firstOrNull { module ->
            val directory = module.directory.value
            roots[module.buildRoot]?.repository == artifact.ref.repository &&
                (directory.isEmpty() || artifact.ref.path.value.startsWith("$directory/"))
        }
}
