package io.github.krosstack.kscope.diagram.flow

import io.github.krosstack.kscope.model.DescriptorSegment
import io.github.krosstack.kscope.model.ParsedSymbolId
import io.github.krosstack.kscope.model.Symbol
import io.github.krosstack.kscope.model.SymbolId

internal data class DeclaringType(val id: SymbolId, val name: String)

public fun declaringTypeId(symbol: Symbol): SymbolId? = declaringType(symbol)?.id

internal fun declaringType(symbol: Symbol): DeclaringType? {
    val hasTypeContainer = symbol.kind.id.startsWith("kotlin.") || symbol.kind.id.startsWith("java.") ||
        symbol.kind.id in schemaMembers
    val container = symbol.container
    val identity = container?.identity() as? ParsedSymbolId.Valid
    val segment = identity?.identity?.descriptor?.segments?.lastOrNull() as? DescriptorSegment.Type
    if (!hasTypeContainer || container == null || segment == null) return null
    return DeclaringType(container, segment.name)
}

private val schemaMembers = setOf(
    "sqldelight.column",
    "room.schema.field",
    "proto.message",
    "proto.enum",
    "proto.field",
    "proto.enum-constant",
    "proto.oneof",
    "proto.rpc",
)
