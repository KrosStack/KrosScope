package io.github.krosstack.kscope.service.map.explorer

import io.github.krosstack.kscope.model.ParsedSymbolId
import io.github.krosstack.kscope.model.Scope
import io.github.krosstack.kscope.model.SourceSetRole
import io.github.krosstack.kscope.model.Symbol
import io.github.krosstack.kscope.model.SymbolCategory
import io.github.krosstack.kscope.model.SymbolDescriptor
import io.github.krosstack.kscope.model.SymbolIdentity
import io.github.krosstack.kscope.model.SymbolKind
import io.github.krosstack.kscope.service.map.WorkspaceMap
import io.github.krosstack.kscope.service.map.WorkspaceMapBuilder
import io.github.krosstack.kscope.service.map.artifactAt
import io.github.krosstack.kscope.service.map.explorer.tree.assertUniqueIds
import io.github.krosstack.kscope.service.map.explorer.tree.explorerTree
import io.github.krosstack.kscope.service.map.moduleOf
import io.github.krosstack.kscope.service.map.sampleFacts
import io.github.krosstack.kscope.service.map.sourceSetOf
import io.github.krosstack.kscope.service.map.structureOf
import io.github.krosstack.kscope.service.map.symbolOf

internal class ExplorerFixture {
    val module = moduleOf(":app", "app")
    val main = sourceSetOf(module, "main")
    val tests = sourceSetOf(module, "checks").copy(role = SourceSetRole.UNIT_TEST)
    val file = "app/src/main/Subject.kt"
    val testFile = "app/src/checks/SubjectTest.kt"
    val fileId = "f:repo//$file"

    fun symbol(name: String, kind: String = "kotlin.function", line: Int = 1, owner: Symbol? = null): Symbol {
        val category = category(kind)
        val prefix = (owner?.id?.identity() as? ParsedSymbolId.Valid)?.identity?.descriptor
            ?: SymbolDescriptor().namespace("sample")
        val descriptor = when (category) {
            SymbolCategory.TYPE -> prefix.type(name)
            SymbolCategory.CALLABLE -> prefix.method(name)
            else -> prefix.term(name)
        }
        val id = SymbolIdentity.workspace(module.id, main.name, descriptor).toSymbolId()
        return symbolOf(id.value, file, line = line, container = owner?.id?.value).copy(
            name = name,
            kind = SymbolKind(kind, category),
            scope = Scope(sourceSet = main.id),
        )
    }

    fun map(vararg symbols: Symbol): WorkspaceMap = map(symbols.toList())

    fun map(symbols: List<Symbol>): WorkspaceMap = WorkspaceMapBuilder(
        facts(symbols),
    ).build().also { it.explorerTree().root.assertUniqueIds() }

    fun facts(symbols: List<Symbol>) = sampleFacts().copy(
        structure = structureOf(listOf(module), listOf(main, tests)),
        artifacts = listOf(artifactAt(file, main, lines = 29_351), artifactAt(testFile, tests, lines = 1)),
        symbols = symbols,
        relationships = emptyList(),
    )

    private fun category(kind: String): SymbolCategory = when {
        kind in CONTRACT_KINDS -> SymbolCategory.CONTRACT
        SCHEMA_PREFIXES.any(kind::startsWith) -> SymbolCategory.SCHEMA
        kind.startsWith("android.resource.") -> SymbolCategory.RESOURCE
        else -> sourceCategory(kind)
    }

    private fun sourceCategory(kind: String): SymbolCategory = when (kind.substringAfterLast('.')) {
        "class", "interface", "object", "enum", "typealias", "annotation", "record" -> SymbolCategory.TYPE
        "property", "field", "parameter", "enum-entry", "enum-constant" -> SymbolCategory.VARIABLE
        else -> SymbolCategory.CALLABLE
    }

    private companion object {
        val CONTRACT_KINDS = setOf("jni.function", "jni.native-function", "ktor.route", "openapi.operation")
        val SCHEMA_PREFIXES = listOf("proto.", "openapi.", "sqldelight.", "room.schema.")
    }
}
