package io.github.krosstack.kscope.diagram.flow.name

private const val INITIAL_PARAMETERS = 2

/** Returns suffixes in input order, retaining every parameter when overloads have identical display types. */
public fun parameterSuffixes(names: List<DeclarationName>): List<String> {
    val callables = names.indices.filter { names[it].parameterTypes != null }
    val groups = callables.groupBy { names[it].owner to names[it].displayName }
    return names.mapIndexed { index, name ->
        val group = groups[name.owner to name.displayName].orEmpty()
        if (name.parameterTypes == null || group.size < 2) "" else suffixAt(index, names, group)
    }
}

private fun suffixAt(index: Int, names: List<DeclarationName>, group: List<Int>): String {
    val parameters = checkNotNull(names[index].parameterTypes)
    val longest = group.maxOf { checkNotNull(names[it].parameterTypes).size }
    var count = minOf(INITIAL_PARAMETERS, longest)
    while (count < longest && hasSamePrefix(index, names, group, count)) {
        count++
    }
    val shown = parameters.take(count) + if (count < parameters.size) listOf("…") else emptyList()
    return shown.joinToString(", ", "(", ")")
}

private fun hasSamePrefix(index: Int, names: List<DeclarationName>, group: List<Int>, count: Int): Boolean {
    val parameters = checkNotNull(names[index].parameterTypes)
    return group.filter { it != index }.any {
        val other = checkNotNull(names[it].parameterTypes)
        other.take(count) == parameters.take(count) && (other.size > count) == (parameters.size > count)
    }
}
