package io.github.krosstack.kscope.service.map.explorer.search

import io.github.krosstack.kscope.service.map.explorer.declaration.ExplorerDeclaration

internal data class SearchCandidate(val closeness: Int, val declaration: ExplorerDeclaration)
