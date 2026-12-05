package io.github.krosstack.kscope.diagram.flow.walk.type

import io.github.krosstack.kscope.diagram.fixture.dependsOn
import io.github.krosstack.kscope.diagram.flow.FlowRequest
import io.github.krosstack.kscope.diagram.flow.walk.FlowWorld
import io.github.krosstack.kscope.model.ModuleId
import io.github.krosstack.kscope.model.NodeRef
import io.github.krosstack.kscope.model.RelationKind

internal class TypeAggregationWorld {
    val fixture = FlowWorld()
    val root = fixture.type("Model")
    val store = fixture.type("Store")

    fun downstreamStarter(): FlowRequest {
        val start = fixture.function("start", root)
        fixture.call(start, fixture.function("save", store))
        fixture.call(fixture.function("render", store), start)
        return FlowRequest(root.value)
    }

    fun repeatedFacts(): FlowRequest {
        val write = fixture.function("write", store)
        fixture.call(fixture.function("a", root, line = 1), write)
        fixture.call(fixture.function("b", root, line = 2), write)
        fixture.call(write, fixture.function("tail", fixture.type("Tail")))
        fixture.world.unresolvedCall(write, 3)
        val fake = fixture.function("write", fixture.type("Fake", module = "doubles"))
        fixture.step(fake, write, RelationKind.OVERRIDES)
        fixture.world.dependsOn(
            ModuleId("alpha//:app"),
            NodeRef.OfModule(ModuleId("alpha//:doubles")),
            configuration = "testImplementation",
        )
        return FlowRequest(root.value, depth = 1)
    }

    fun passedStarter(): FlowRequest {
        val first = fixture.function("a", root, line = 1)
        val second = fixture.function("b", root, line = 2)
        val callback = fixture.function("callback", store)
        fixture.step(first, callback, RelationKind.REFERENCES, "callable-reference")
        fixture.call(callback, second)
        fixture.call(callback, fixture.function("hidden"), 2)
        return FlowRequest(root.value)
    }
}
