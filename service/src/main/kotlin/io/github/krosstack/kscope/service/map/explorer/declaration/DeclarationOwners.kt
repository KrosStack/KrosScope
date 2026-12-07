package io.github.krosstack.kscope.service.map.explorer.declaration

import io.github.krosstack.kscope.diagram.flow.declaringTypeId
import io.github.krosstack.kscope.model.Symbol
import io.github.krosstack.kscope.model.SymbolId
import io.github.krosstack.kscope.model.Visibility

internal class DeclarationOwners(private val symbols: Map<SymbolId, Symbol>) {
    fun of(symbol: Symbol): SymbolId? = declaringTypeId(symbol)

    fun isLocal(symbol: Symbol): Boolean = containers(symbol).any {
        it.visibility == Visibility.LOCAL || it.kind.id in LOCAL_SCOPES
    }

    private fun containers(symbol: Symbol): List<Symbol> {
        val visited = mutableSetOf(symbol.id)
        val containers = mutableListOf<Symbol>()
        var current = symbol.container
        while (current != null && visited.add(current)) {
            val parent = symbols[current] ?: break
            containers += parent
            current = parent.container
        }
        return containers
    }

    private companion object {
        val LOCAL_SCOPES = setOf(
            "kotlin.function",
            "kotlin.constructor",
            "kotlin.property",
            "kotlin.parameter",
            "kotlin.type-parameter",
            "java.method",
            "java.constructor",
            "java.field",
            "java.parameter",
            "java.type-parameter",
        )
    }
}
