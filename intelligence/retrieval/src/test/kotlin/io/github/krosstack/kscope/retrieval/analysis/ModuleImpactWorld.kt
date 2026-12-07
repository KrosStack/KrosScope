package io.github.krosstack.kscope.retrieval.analysis

import io.github.krosstack.kscope.model.BuildRoot
import io.github.krosstack.kscope.model.BuildRootId
import io.github.krosstack.kscope.model.BuildSystem
import io.github.krosstack.kscope.model.Certainty
import io.github.krosstack.kscope.model.EvidenceClass
import io.github.krosstack.kscope.model.Module
import io.github.krosstack.kscope.model.ModuleId
import io.github.krosstack.kscope.model.RepoPath
import io.github.krosstack.kscope.model.Repository
import io.github.krosstack.kscope.model.RepositoryId
import io.github.krosstack.kscope.model.Scope
import io.github.krosstack.kscope.model.SourceLocation
import io.github.krosstack.kscope.model.Symbol
import io.github.krosstack.kscope.model.SymbolCategory
import io.github.krosstack.kscope.model.SymbolDescriptor
import io.github.krosstack.kscope.model.SymbolIdentity
import io.github.krosstack.kscope.model.SymbolKind
import io.github.krosstack.kscope.model.SymbolOrigin
import io.github.krosstack.kscope.model.TextRange
import io.github.krosstack.kscope.model.Visibility
import io.github.krosstack.kscope.retrieval.RetrievalFixture
import io.github.krosstack.kscope.retrieval.artifact
import io.github.krosstack.kscope.spi.graph.GraphReader
import io.github.krosstack.kscope.spi.graph.WorkspaceStructure

internal class ModuleImpactWorld {
    val files = listOf(artifact("library/Library.kt"), artifact("app/App.kt"))
    private val root = BuildRoot(BuildRootId("test//"), RepositoryId("test"), RepoPath(""), BuildSystem.GRADLE)
    val library = module("library")
    val app = module("app")

    fun reader(fixture: RetrievalFixture): GraphReader = object : GraphReader by fixture {
        override fun structure() = WorkspaceStructure(
            listOf(Repository(root.repository, "test", null, null, RepoPath("test"))),
            listOf(root),
            listOf(library, app),
            emptyList(),
            emptyList(),
            emptyList(),
        )
    }

    fun declaration(name: String, module: Module): Symbol {
        val file = files.single { it.ref.path.value.startsWith("${module.directory.value}/") }
        val site = SourceLocation(file.ref, TextRange(1, 1, 1, 11))
        return Symbol(
            id = SymbolIdentity.workspace(module.id, "main", SymbolDescriptor().method(name)).toSymbolId(),
            kind = SymbolKind("kotlin.function", SymbolCategory.CALLABLE),
            name = name,
            qualifiedName = name,
            signature = "fun $name()",
            container = null,
            visibility = Visibility.PUBLIC,
            flags = emptySet(),
            origin = SymbolOrigin.Source,
            declaration = site,
            nameLocation = site,
            documentation = null,
            scope = Scope(),
            evidenceClass = EvidenceClass.COMPILER,
            certainty = Certainty.EXACT,
        )
    }

    private fun module(name: String) = Module(
        ModuleId("${root.id.value}:$name"),
        root.id,
        ":$name",
        RepoPath(name),
        emptyList(),
        emptySet(),
        null,
        EvidenceClass.BUILD_MODEL,
        Certainty.EXACT,
    )
}
