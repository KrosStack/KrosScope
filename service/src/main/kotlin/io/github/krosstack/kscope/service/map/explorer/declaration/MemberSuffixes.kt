package io.github.krosstack.kscope.service.map.explorer.declaration

import io.github.krosstack.kscope.diagram.flow.name.parameterSuffixes

internal fun memberSuffixes(declarations: List<ExplorerDeclaration>): Map<String, String> = declarations
    .groupBy { it.owner ?: it.symbol.container }.values.flatMap { members ->
        members.map { it.symbol.id.value }.zip(parameterSuffixes(members.map { it.name }))
    }.toMap()
