package io.github.krosstack.kscope.diagram.flow

import io.github.krosstack.kscope.model.Symbol
import kotlinx.serialization.Serializable

@Serializable
public sealed interface FlowResult {
    @Serializable
    public data class Built(public val flow: Flow) : FlowResult

    @Serializable
    public data class NotFound(public val node: String?) : FlowResult

    @Serializable
    public data class Ambiguous(public val node: String, public val candidates: List<Symbol>) : FlowResult

    @Serializable
    public data class NotSupported(public val symbol: Symbol) : FlowResult
}
