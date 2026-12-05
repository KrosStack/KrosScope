package io.github.krosstack.kscope.diagram.flow

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
public enum class FlowKind {
    @SerialName("declaration")
    DECLARATION,

    @SerialName("type")
    TYPE,
}
