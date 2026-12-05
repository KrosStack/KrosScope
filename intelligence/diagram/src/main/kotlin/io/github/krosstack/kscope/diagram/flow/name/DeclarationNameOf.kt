package io.github.krosstack.kscope.diagram.flow.name

import io.github.krosstack.kscope.diagram.flow.declaringType
import io.github.krosstack.kscope.model.DescriptorSegment
import io.github.krosstack.kscope.model.ParsedSymbolId
import io.github.krosstack.kscope.model.Symbol
import io.github.krosstack.kscope.model.SymbolOrigin

/**
 * Uses [Symbol.name] for the name and [Symbol.id] for extension receivers and callable parameter types.
 * The producer kind determines whether [Symbol.container] is a declaring type; its final segment names the owner.
 * Home is that owner, otherwise the declaration file, otherwise the generator when no file exists.
 */
public fun declarationName(symbol: Symbol): DeclarationName {
    val parsed = symbol.id.identity() as? ParsedSymbolId.Valid
    val method = parsed?.identity?.descriptor?.segments?.lastOrNull() as? DescriptorSegment.Method
    val owner = declaringType(symbol)?.name
    val file = symbol.declaration?.artifact?.path?.value?.substringAfterLast('/')
    val generator = (symbol.origin as? SymbolOrigin.Generated)?.generator
    val types = method?.let { ParameterTypes.parse(it.disambiguator) }
    val receiverType = types?.firstOrNull()?.takeIf { it.startsWith("this:") }?.removePrefix("this:")
    val receiver = if (generator == "compose.res" && receiverType != null) "Res.$receiverType" else receiverType
    val parameters = types?.takeUnless { symbol.kind.id.substringAfterLast('.') == "property" }
        ?.drop(if (receiverType == null) 0 else 1)
    return DeclarationName(symbol.name, owner, owner ?: file ?: generator, parameters, receiver)
}
