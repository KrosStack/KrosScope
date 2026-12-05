package io.github.krosstack.kscope.service.map.explorer.link

import io.github.krosstack.kscope.diagram.flow.name.DeclarationName
import io.github.krosstack.kscope.diagram.flow.name.LibraryDeclaration
import io.github.krosstack.kscope.model.SymbolId

internal class SymbolLabels(id: SymbolId) {
    private val declaration = LibraryDeclaration(id)
    private val initialOwners = if (declaration.isType) 0 else declaration.owningTypes.size
    val names: List<String> = (initialOwners..declaration.owningTypes.size).map { count ->
        (declaration.owningTypes.takeLast(count) + declaration.simpleName).joinToString(".")
    }.let { types ->
        types + listOf(declaration.namespace, types.last()).filter { it.isNotEmpty() }.joinToString(".")
    }
    val name: String = names.first()
    val display: DeclarationName = DeclarationName(name, null, null, declaration.parameterTypes)
    val namespace: String = declaration.namespace
    val library: String? = declaration.library
}
