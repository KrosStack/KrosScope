package io.github.krosstack.kscope.service.graph

import io.github.krosstack.kscope.diagram.flow.name.declarationName
import io.github.krosstack.kscope.model.DescriptorSegment
import io.github.krosstack.kscope.model.ParsedSymbolId
import io.github.krosstack.kscope.model.Symbol

/**
 * Whether [owner] is a name this symbol is shown with in front of its own: the enclosing type names, the extension
 * receiver, or the enclosing type names followed by the receiver.
 */
internal fun Symbol.matchesMemberOwner(owner: String): Boolean {
    val identity = (container?.identity() as? ParsedSymbolId.Valid)?.identity
    val enclosing = identity?.descriptor?.segments.orEmpty().filterIsInstance<DescriptorSegment.Type>().map { it.name }
    val receiver = declarationName(this).receiver
    return enclosing.endWith(owner) || (receiver != null && receiverOwner(owner, receiver, enclosing))
}

private fun receiverOwner(owner: String, receiver: String, enclosing: List<String>): Boolean =
    owner == receiver || (owner.endsWith(".$receiver") && enclosing.endWith(owner.dropLast(receiver.length + 1)))

private fun List<String>.endWith(owner: String): Boolean {
    val names = owner.split('.')
    return takeLast(names.size) == names
}
