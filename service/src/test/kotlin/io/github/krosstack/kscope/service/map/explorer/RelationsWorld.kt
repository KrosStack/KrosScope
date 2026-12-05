package io.github.krosstack.kscope.service.map.explorer

import io.github.krosstack.kscope.model.Certainty
import io.github.krosstack.kscope.model.Module
import io.github.krosstack.kscope.model.NodeRef
import io.github.krosstack.kscope.model.ParsedSymbolId
import io.github.krosstack.kscope.model.ReasonCode
import io.github.krosstack.kscope.model.RelationKind
import io.github.krosstack.kscope.model.Relationship
import io.github.krosstack.kscope.model.Resolution
import io.github.krosstack.kscope.model.Scope
import io.github.krosstack.kscope.model.SourceSet
import io.github.krosstack.kscope.model.SourceSetRole
import io.github.krosstack.kscope.model.Symbol
import io.github.krosstack.kscope.model.SymbolCategory
import io.github.krosstack.kscope.model.SymbolDescriptor
import io.github.krosstack.kscope.model.SymbolIdentity
import io.github.krosstack.kscope.model.SymbolKind
import io.github.krosstack.kscope.service.map.WorkspaceMap
import io.github.krosstack.kscope.service.map.WorkspaceMapBuilder
import io.github.krosstack.kscope.service.map.artifactAt
import io.github.krosstack.kscope.service.map.edge
import io.github.krosstack.kscope.service.map.moduleOf
import io.github.krosstack.kscope.service.map.sampleFacts
import io.github.krosstack.kscope.service.map.sourceSetOf
import io.github.krosstack.kscope.service.map.structureOf
import io.github.krosstack.kscope.service.map.symbolOf
import io.github.krosstack.kscope.service.map.tree.MapFacts

internal class RelationsWorld(modulePaths: List<String> = listOf(":app", ":one", ":two", ":declaredOnly")) {
    val modules = modulePaths.associateWith { moduleOf(it, it.drop(1).replace(':', '/')) }
    val main = modules.mapValues { sourceSetOf(it.value, "main") }
    val tests = modules.mapValues { sourceSetOf(it.value, "checks").copy(role = SourceSetRole.UNIT_TEST) }
    val symbols = mutableListOf<Symbol>()
    val links = mutableListOf<Relationship>()

    fun symbol(module: String, name: String, kind: String = "kotlin.function", owner: Symbol? = null): Symbol =
        create(modules.getValue(module), name, kind, owner, main.getValue(module)).also { symbols += it }

    fun testSymbol(module: String, name: String): Symbol =
        create(modules.getValue(module), name, "kotlin.function", null, tests.getValue(module))
            .also { symbols += it }

    fun overload(module: String, name: String, parameter: String): Symbol {
        val base = create(modules.getValue(module), name, "kotlin.function", null, main.getValue(module))
        val id = SymbolIdentity.workspace(
            modules.getValue(module).id,
            "main",
            SymbolDescriptor().namespace("sample").method(name, parameter),
        ).toSymbolId()
        return base.copy(id = id).also { symbols += it }
    }

    fun link(
        from: Symbol,
        to: Symbol,
        kind: RelationKind = RelationKind.CALLS,
        certainty: Certainty = Certainty.EXACT,
    ) {
        links += edge(NodeRef.OfSymbol(from.id), NodeRef.OfSymbol(to.id), kind, certainty)
    }

    fun open(from: Symbol, hint: String, kind: RelationKind = RelationKind.CALLS) {
        links += edge(NodeRef.OfSymbol(from.id), NodeRef.OfSymbol(from.id), kind).copy(
            resolution = Resolution.Unresolved(hint, ReasonCode("test.outside")),
        )
    }

    fun map(): WorkspaceMap = WorkspaceMapBuilder(facts()).build()

    fun facts(): MapFacts = sampleFacts().copy(
        structure = structureOf(modules.values.toList(), main.values.toList() + tests.values.toList()),
        artifacts = symbols.map { symbol ->
            val sourceSet = (main.values + tests.values).first { it.id == symbol.scope.sourceSet }
            artifactAt(checkNotNull(symbol.declaration).artifact.path.value, sourceSet)
        }.distinctBy { it.ref },
        symbols = symbols.toList(),
        relationships = links.toList(),
    )

    private fun create(module: Module, name: String, kind: String, owner: Symbol?, sourceSet: SourceSet): Symbol {
        val category = when (kind.substringAfterLast('.')) {
            "class", "interface", "object" -> SymbolCategory.TYPE
            "property", "field" -> SymbolCategory.VARIABLE
            else -> SymbolCategory.CALLABLE
        }
        val prefix = (owner?.id?.identity() as? ParsedSymbolId.Valid)?.identity?.descriptor
            ?: SymbolDescriptor().namespace("sample")
        val descriptor = when (category) {
            SymbolCategory.TYPE -> prefix.type(name)
            SymbolCategory.CALLABLE -> prefix.method(name)
            else -> prefix.term(name)
        }
        val id = SymbolIdentity.workspace(module.id, sourceSet.name, descriptor).toSymbolId()
        val path = owner?.declaration?.artifact?.path?.value ?: "${module.directory.value}/${sourceSet.name}/$name.kt"
        return symbolOf(id.value, path, container = owner?.id?.value).copy(
            name = name,
            kind = SymbolKind(kind, category),
            scope = Scope(sourceSet = sourceSet.id),
        )
    }
}
