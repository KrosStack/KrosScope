package io.github.krosstack.kscope.service.map.explorer.selection

import io.github.krosstack.kscope.model.SymbolId
import io.github.krosstack.kscope.service.map.explorer.declaration.ExplorerDeclaration
import io.github.krosstack.kscope.service.map.explorer.declaration.memberSuffixes

internal class SelectionMembers(private val declarations: List<ExplorerDeclaration>) {
    private val suffixes = memberSuffixes(declarations)
    private val byId = declarations.associateBy { it.symbol.id }
    private val children = declarations.groupBy { (it.owner ?: it.symbol.container)?.takeIf(byId::containsKey) }

    fun build(): List<SelectionMember> {
        val result = mutableListOf<SelectionMember>()
        val visited = mutableSetOf<String>()
        append(null, 0, result, visited)
        declarations.sortedWith(ORDER).filter { it.symbol.id.value !in visited }.forEach { declaration ->
            appendRow(declaration, 0, result, visited)
        }
        return result
    }

    private fun append(
        holder: SymbolId?,
        depth: Int,
        result: MutableList<SelectionMember>,
        visited: MutableSet<String>,
    ) {
        children[holder].orEmpty().sortedWith(ORDER).forEach { appendRow(it, depth, result, visited) }
    }

    private fun appendRow(
        declaration: ExplorerDeclaration,
        depth: Int,
        result: MutableList<SelectionMember>,
        visited: MutableSet<String>,
    ) {
        val symbol = declaration.symbol
        if (visited.add(symbol.id.value)) {
            val suffix = suffixes.getValue(symbol.id.value)
            result += SelectionMember(
                node = checkNotNull(declaration.branch).id,
                symbol = symbol.id.value,
                name = displayName(declaration.name.displayName),
                role = declaration.role.role,
                proof = declaration.role.proof,
                depth = depth,
                rest = suffix.ifEmpty { MemberSignature(declaration).rest() }.takeIf { it.isNotEmpty() },
                line = symbol.declaration?.range?.startLine,
            )
            append(symbol.id, depth + 1, result, visited)
        }
    }

    private companion object {
        val ORDER = compareBy<ExplorerDeclaration>(
            { it.symbol.declaration?.range?.startLine ?: Int.MAX_VALUE },
            { it.symbol.id.value },
        )
    }
}
