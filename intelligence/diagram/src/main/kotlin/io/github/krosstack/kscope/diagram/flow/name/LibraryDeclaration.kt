package io.github.krosstack.kscope.diagram.flow.name

import io.github.krosstack.kscope.model.DescriptorSegment
import io.github.krosstack.kscope.model.ParsedSymbolId
import io.github.krosstack.kscope.model.SymbolDescriptor
import io.github.krosstack.kscope.model.SymbolEcosystem
import io.github.krosstack.kscope.model.SymbolId

public class LibraryDeclaration(id: SymbolId) {
    private val identity = (id.identity() as? ParsedSymbolId.Valid)?.identity
    private val segments = identity?.descriptor?.segments.orEmpty()
    private val terminal = segments.lastOrNull()
    private val ownerSegments = segments.dropLast(1).let { preceding ->
        preceding.take(preceding.indexOfLast { it is DescriptorSegment.Type } + 1)
    }

    public val simpleName: String = terminal?.name ?: id.value
    public val owningTypes: List<String> = ownerSegments.filterIsInstance<DescriptorSegment.Type>().map { it.name }
    public val owner: SymbolId? = identity?.takeIf { ownerSegments.isNotEmpty() }
        ?.copy(descriptor = SymbolDescriptor(ownerSegments))?.toSymbolId()
    public val parameterTypes: List<String>? = (terminal as? DescriptorSegment.Method)
        ?.let { ParameterTypes.parse(it.disambiguator) }
    public val isConstructor: Boolean = terminal is DescriptorSegment.Method && terminal.name == "<init>"
    public val isType: Boolean = terminal is DescriptorSegment.Type
    public val namespace: String = segments.filterIsInstance<DescriptorSegment.Namespace>()
        .joinToString(".") { it.name }
    public val library: String? = identity?.takeIf { it.ecosystem != SymbolEcosystem.GRADLE }?.let {
        it.unit.takeUnless { unit -> unit == "." } ?: it.ecosystem.token
    }
}
