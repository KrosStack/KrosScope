package io.github.krosstack.kscope.diagram.flow.role

import io.github.krosstack.kscope.diagram.fixture.SymbolWorld
import io.github.krosstack.kscope.model.Symbol
import io.github.krosstack.kscope.model.SymbolCategory
import io.github.krosstack.kscope.model.SymbolFlag
import io.github.krosstack.kscope.model.SymbolKind
import io.github.krosstack.kscope.model.SymbolOrigin

internal class RoleSymbols {
    private val world = SymbolWorld()

    fun symbol(
        kind: String = "kotlin.function",
        annotations: String = "",
        flags: Set<SymbolFlag> = emptySet(),
        origin: SymbolOrigin = SymbolOrigin.Source,
    ): Symbol {
        val category = when (kind) {
            "kotlin.function", "java.method", "kotlin.constructor", "java.constructor" -> SymbolCategory.CALLABLE
            "kotlin.property", "java.field", "kotlin.enum-entry", "java.enum-constant" -> SymbolCategory.VARIABLE
            else -> SymbolCategory.TYPE
        }
        val id = if (category == SymbolCategory.TYPE) world.type("Subject") else world.function("subject")
        return world.symbols.getValue(id).copy(
            kind = SymbolKind(kind, category),
            attributes = mapOf("annotations" to annotations),
            flags = flags,
            origin = origin,
        )
    }
}
