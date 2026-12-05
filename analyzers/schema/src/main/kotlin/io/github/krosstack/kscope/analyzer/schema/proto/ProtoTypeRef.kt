package io.github.krosstack.kscope.analyzer.schema.proto

import io.github.krosstack.kscope.model.SymbolId

internal class ProtoTypeRef(
    val kotlinName: String,
    val isEnum: Boolean,
    val firstConstant: String?,
    val symbol: SymbolId?,
)
