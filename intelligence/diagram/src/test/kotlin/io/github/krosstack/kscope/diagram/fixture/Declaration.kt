package io.github.krosstack.kscope.diagram.fixture

import io.github.krosstack.kscope.model.SymbolId
import io.github.krosstack.kscope.model.SymbolKind

internal data class Declaration(
    val name: String,
    val kind: SymbolKind,
    val owner: SymbolId?,
    val module: String,
    val file: String,
)
