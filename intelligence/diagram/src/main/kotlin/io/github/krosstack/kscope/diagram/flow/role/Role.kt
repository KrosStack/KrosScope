package io.github.krosstack.kscope.diagram.flow.role

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
public enum class Role {
    @SerialName("ui-function")
    UI_FUNCTION,

    @SerialName("view-model")
    VIEW_MODEL,

    @SerialName("database")
    DATABASE,

    @SerialName("interface")
    INTERFACE,

    @SerialName("class")
    CLASS,

    @SerialName("function")
    FUNCTION,

    @SerialName("property")
    PROPERTY,

    @SerialName("test")
    TEST,

    @SerialName("generated")
    GENERATED,
}
