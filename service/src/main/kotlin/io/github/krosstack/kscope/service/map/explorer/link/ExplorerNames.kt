package io.github.krosstack.kscope.service.map.explorer.link

import io.github.krosstack.kscope.diagram.flow.name.DeclarationName
import io.github.krosstack.kscope.diagram.flow.name.parameterSuffixes
import io.github.krosstack.kscope.model.SymbolId
import io.github.krosstack.kscope.service.map.explorer.declaration.ExplorerDeclaration

internal object ExplorerNames {
    fun labels(declarations: List<ExplorerDeclaration>): Map<String, String> {
        val names = declarations.associate {
            it.symbol.id.value to it.name.copy(name = name(it), owner = null, receiver = null)
        }
        return labels(names)
    }

    fun peerLabels(declarations: Map<SymbolId, ExplorerDeclaration?>): Map<String, String> {
        val libraries = declarations.filterValues { it == null }.keys.associate { it.value to SymbolLabels(it) }
        val names = declarations.entries.associate { (id, declaration) ->
            val name = declaration?.name?.copy(name = name(declaration), owner = null, receiver = null)
                ?: libraries.getValue(id.value).display
            id.value to name
        }
        val labels = labels(names)
        val candidates = labels.mapValues { (id, label) ->
            val library = libraries[id]
            library?.names?.map { it + label.removePrefix(library.name) } ?: listOf(label)
        }
        return qualify(candidates)
    }

    fun <T> qualify(candidates: Map<T, List<String>>): Map<T, String> {
        val positions = candidates.mapValues { 0 }.toMutableMap()
        var labels = candidates.mapValues { it.value.first() }
        while (true) {
            val repeats = labels.values.groupingBy { it }.eachCount()
            val advancing = candidates.keys.filter { key ->
                val isRepeated = repeats.getValue(labels.getValue(key)) > 1
                val canQualify = positions.getValue(key) < candidates.getValue(key).lastIndex
                isRepeated && canQualify
            }
            if (advancing.isEmpty()) break
            advancing.forEach { positions[it] = positions.getValue(it) + 1 }
            labels = candidates.mapValues { (key, names) -> names[positions.getValue(key)] }
        }
        return labels
    }

    fun name(declaration: ExplorerDeclaration): String =
        listOfNotNull(declaration.name.owner, declaration.name.displayName).joinToString(".")

    fun memberLabels(declarations: List<ExplorerDeclaration>): Map<String, String> {
        val labels = labels(declarations)
        return declarations.associate { declaration ->
            val owner = declaration.name.owner?.plus(".").orEmpty()
            declaration.symbol.id.value to labels.getValue(declaration.symbol.id.value).removePrefix(owner)
        }
    }

    private fun labels(declarations: Map<String, DeclarationName>): Map<String, String> {
        val names = declarations.values.toList()
        val repeats = names.groupingBy { it.name }.eachCount()
        val suffixes = parameterSuffixes(names)
        return declarations.keys.mapIndexed { position, id ->
            val name = names[position]
            val types = name.parameterTypes
            val suffix = suffixes[position].ifEmpty {
                if (repeats.getValue(name.name) > 1 && types != null) {
                    types.joinToString(", ", "(", ")")
                } else {
                    ""
                }
            }
            id to name.name + suffix
        }.toMap()
    }
}
