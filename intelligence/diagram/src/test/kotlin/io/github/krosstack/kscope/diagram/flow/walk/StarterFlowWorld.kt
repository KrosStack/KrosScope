package io.github.krosstack.kscope.diagram.flow.walk

import io.github.krosstack.kscope.diagram.flow.FlowRequest
import io.github.krosstack.kscope.model.RelationKind

internal class StarterFlowWorld {
    val fixture = FlowWorld()
    val root = fixture.function("root")
    val middle = fixture.function("middle")
    val caller = fixture.function("caller")
    val tail = fixture.function("tail")
    val end = fixture.function("end")

    init {
        fixture.call(root, middle)
        fixture.call(caller, root)
        fixture.call(caller, tail, 2)
        fixture.call(tail, end)
    }

    fun called() {
        fixture.call(middle, caller)
    }

    fun passed() {
        fixture.step(middle, caller, RelationKind.REFERENCES, "callable-reference")
    }

    fun limited(): FlowRequest = FlowRequest(root.value, depth = 1)
}
