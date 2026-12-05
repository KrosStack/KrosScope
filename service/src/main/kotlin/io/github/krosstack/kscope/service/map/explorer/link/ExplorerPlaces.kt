package io.github.krosstack.kscope.service.map.explorer.link

import io.github.krosstack.kscope.diagram.flow.role.Role
import io.github.krosstack.kscope.model.ArtifactRef
import io.github.krosstack.kscope.model.NodeRef
import io.github.krosstack.kscope.service.map.explorer.ExplorerIndex
import io.github.krosstack.kscope.service.map.explorer.declaration.ExplorerDeclaration
import io.github.krosstack.kscope.service.map.explorer.tree.ExplorerBranch

internal class ExplorerPlaces(private val index: ExplorerIndex) {
    val modules = DeclarationModules(index)
    private val modulePaths = index.data.facts?.structure?.modules.orEmpty().associate { "m:${it.id.value}" to it.path }
    private val testCode = index.testCode

    fun moduleName(branch: ExplorerBranch): String = modulePaths[branch.id] ?: branch.label

    fun repository(branch: ExplorerBranch?): ExplorerBranch? = branch?.trail()?.firstOrNull { it.kind == "repository" }

    fun otherRepository(here: ExplorerBranch?, there: ExplorerBranch?): String? = repository(there)
        ?.takeIf { it.id != repository(here)?.id }?.label

    fun file(ref: ArtifactRef): FilePlace? = index.tree.nodes["f:${ref.repository.value}//${ref.path.value}"]
        ?.takeIf { it.kind == "file" }?.let(::file)

    fun file(node: NodeRef): FilePlace? = index.tree.placements.getOrNull(index.data.index.of(node))
        ?.takeIf { it.kind == "file" }?.let(::file)

    fun artifact(branch: ExplorerBranch): ArtifactRef? = modules.artifact(branch)?.ref

    fun file(branch: ExplorerBranch): FilePlace {
        val module = modules.of(branch)
        return FilePlace(
            branch = branch,
            group = module?.id?.value ?: branch.module().id,
            module = module?.let(modules::name),
            repository = repository(branch)?.label,
        )
    }

    fun where(declaration: ExplorerDeclaration): String = listOfNotNull(
        repository(declaration.branch)?.label,
        modules.of(declaration)?.let(modules::name),
    ).joinToString(" ")

    fun isTest(declaration: ExplorerDeclaration): Boolean = testCode.isTest(declaration.symbol)

    fun role(declaration: ExplorerDeclaration): Role = if (declaration.symbol.kind.id in PROPERTIES) {
        Role.PROPERTY
    } else {
        declaration.role.role
    }

    private companion object {
        val PROPERTIES = setOf("kotlin.property", "java.field")
    }
}
