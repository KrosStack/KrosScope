package io.github.krosstack.kscope.diagram.flow

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
public enum class FlowStepKind {
    @SerialName("calls")
    CALLS,

    @SerialName("passes")
    PASSES,

    @SerialName("native")
    NATIVE,

    @SerialName("serves")
    SERVES,

    @SerialName("loads")
    LOADS,

    @SerialName("generates")
    GENERATES,

    @SerialName("from")
    FROM,

    @SerialName("implemented")
    IMPLEMENTED,

    @SerialName("reads")
    READS,

    @SerialName("queries")
    QUERIES,
}

internal val FlowStepKind.followsTarget: Boolean
    get() = this != FlowStepKind.PASSES && this != FlowStepKind.QUERIES

internal val FlowStepKind.precedence: Int
    get() = when (this) {
        FlowStepKind.IMPLEMENTED -> 1
        FlowStepKind.PASSES, FlowStepKind.QUERIES -> 2
        else -> 0
    }
