package io.github.krosstack.kscope.service.map.explorer.declaration

import io.github.krosstack.kscope.diagram.dependency.isTestCode
import io.github.krosstack.kscope.diagram.flow.name.declarationName
import io.github.krosstack.kscope.diagram.flow.role.RoleResolver
import io.github.krosstack.kscope.model.DescriptorSegment
import io.github.krosstack.kscope.model.NodeRef
import io.github.krosstack.kscope.model.ParsedSymbolId
import io.github.krosstack.kscope.model.Symbol
import io.github.krosstack.kscope.model.SymbolCategory
import io.github.krosstack.kscope.model.SymbolDescriptor
import io.github.krosstack.kscope.model.SymbolOrigin
import io.github.krosstack.kscope.model.Visibility
import io.github.krosstack.kscope.service.map.MapData
import io.github.krosstack.kscope.service.map.explorer.tree.ExplorerTreeIndex
import io.github.krosstack.kscope.spi.graph.GraphReader

internal class ExplorerDeclarations(data: MapData, tree: ExplorerTreeIndex, reader: GraphReader) {
    private val owners = DeclarationOwners(data.symbols.associateBy { it.id })
    private val roles = RoleResolver(reader)
    private val sourceSets = data.facts?.structure?.sourceSets.orEmpty().associate { it.id to it.role }
    val all: List<ExplorerDeclaration> = data.symbols.map { symbol ->
        val branch = tree.placements.getOrNull(data.index.of(NodeRef.OfSymbol(symbol.id)))
        val testRole = sourceSets[symbol.scope.sourceSet]
        ExplorerDeclaration(
            symbol = symbol,
            name = declarationName(symbol),
            branch = branch,
            owner = owners.of(symbol),
            role = roles.resolve(symbol),
            isTest = testRole?.let { it.isTestCode() } ?: (branch?.isTest() == true),
        )
    }
    val byId: Map<String, ExplorerDeclaration> = all.associateBy { it.symbol.id.value }
    val byNode: Map<String, List<ExplorerDeclaration>> = all.filter { isMember(it.symbol) }
        .groupBy { it.branch?.id.orEmpty() }
    val candidates: List<ExplorerDeclaration> = candidates()

    private fun candidates(): List<ExplorerDeclaration> {
        val eligible = all.filter { isSearchable(it.symbol) && it.branch != null }
        val declared = eligible.filter { it.symbol.declaration != null }.map(::identity).toHashSet()
        return eligible.filter { it.symbol.declaration != null || identity(it) !in declared }
    }

    private fun identity(declaration: ExplorerDeclaration): List<String?> {
        val symbol = declaration.symbol
        val parsed = symbol.id.identity() as? ParsedSymbolId.Valid
        val module = parsed?.identity?.unit ?: symbol.scope.sourceSet?.value?.substringBeforeLast('@')
            ?: declaration.branch?.module()?.id?.removePrefix("m:")
        val segments = parsed?.identity?.descriptor?.segments.orEmpty()
        val namespace = SymbolDescriptor(segments.filterIsInstance<DescriptorSegment.Namespace>()).render()
        val method = segments.lastOrNull() as? DescriptorSegment.Method
        return listOf(
            module,
            namespace,
            ownerIdentity(declaration),
            symbol.name,
            symbol.kind.id,
            method?.disambiguator,
            symbol.id.value.takeIf { parsed == null },
        )
    }

    private fun ownerIdentity(declaration: ExplorerDeclaration): String? {
        val owner = declaration.owner
        val parsed = owner?.identity() as? ParsedSymbolId.Valid
        return parsed?.identity?.copy(sourceSet = ".")?.toSymbolId()?.value ?: owner?.value
    }

    private fun isMember(symbol: Symbol): Boolean = symbol.visibility != Visibility.LOCAL &&
        (symbol.name == "<init>" || !symbol.name.startsWith('<')) &&
        symbol.kind.id.substringAfterLast('.') !in PARAMETERS && !owners.isLocal(symbol)

    private fun isSearchable(symbol: Symbol): Boolean {
        val suffix = symbol.kind.id.substringAfterLast('.')
        val declaredKind = symbol.declaration != null && isDeclaredKind(symbol)
        val generatedKind = symbol.origin is SymbolOrigin.Generated && symbol.kind.id in GENERATED_KINDS
        return isMember(symbol) && suffix !in CONSTRUCTORS &&
            (declaredKind || generatedKind || symbol.kind.id == "jni.native-function")
    }

    private fun isDeclaredKind(symbol: Symbol): Boolean = when (symbol.kind.category) {
        SymbolCategory.TYPE, SymbolCategory.CALLABLE -> true
        else -> symbol.kind.id == "kotlin.property" || isSourceField(symbol)
    }

    private fun isSourceField(symbol: Symbol): Boolean =
        symbol.kind.id == "java.field" && symbol.origin !is SymbolOrigin.Generated

    private companion object {
        val PARAMETERS = setOf("parameter", "type-parameter", "typeParameter")
        val CONSTRUCTORS = setOf("constructor")
        val GENERATED_KINDS = setOf(
            "kotlin.function",
            "kotlin.property",
            "java.method",
            "jni.function",
            "jni.native-function",
        )
    }
}
