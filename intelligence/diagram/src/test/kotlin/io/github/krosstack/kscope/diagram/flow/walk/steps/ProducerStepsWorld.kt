package io.github.krosstack.kscope.diagram.flow.walk.steps

import io.github.krosstack.kscope.diagram.flow.FlowContractWorld
import io.github.krosstack.kscope.diagram.flow.FlowStepKind
import io.github.krosstack.kscope.model.RelationKind

internal class ProducerStepsWorld {
    val contracts = FlowContractWorld()
    val fixture = contracts.fixture
    val root = contracts.contract
    private val owner = fixture.type("Service")
    private val called = fixture.function("called", owner)
    private val passed = fixture.function("callback", owner)
    private val entity = fixture.type("Record")
    private val property = fixture.world.property("state", owner)
    private val implementer = fixture.type("Binder")
    private val anonymous = fixture.world.property("binder", owner)
    private val overriding = fixture.function("dispatch", implementer)
    private val parcelable = fixture.type("Parcel", kind = "java.class")
    private val libraries = listOf("cmake.library", "cargo.library", "ndk.library").map(contracts::library)
    val targets = mapOf(
        FlowStepKind.CALLS to setOf(called),
        FlowStepKind.PASSES to setOf(passed),
        FlowStepKind.NATIVE to setOf(contracts.native),
        FlowStepKind.SERVES to setOf(contracts.route),
        FlowStepKind.LOADS to libraries.toSet(),
        FlowStepKind.GENERATES to setOf(contracts.generated),
        FlowStepKind.FROM to setOf(contracts.external, contracts.operation),
        FlowStepKind.IMPLEMENTED to setOf(implementer, anonymous, overriding, parcelable),
        FlowStepKind.READS to setOf(property),
        FlowStepKind.QUERIES to setOf(entity),
    )

    init {
        val symbol = fixture.world.symbols.getValue(entity)
        fixture.world.symbols[entity] = symbol.copy(attributes = mapOf("annotations" to "androidx.room.Entity"))
        fixture.call(root, called)
        fixture.step(root, passed, RelationKind.REFERENCES, "callable-reference")
        fixture.step(root, contracts.route, RelationKind.BINDS, "openapi-route")
        libraries.forEach { fixture.step(root, it, RelationKind.BINDS, "native-library") }
        fixture.step(root, contracts.generated, RelationKind.GENERATES)
        fixture.step(contracts.operation, root, RelationKind.GENERATES)
        fixture.step(root, implementer, RelationKind.BINDS, "implementer")
        fixture.step(root, anonymous, RelationKind.BINDS, "implementer")
        fixture.step(root, overriding, RelationKind.BINDS, "override")
        fixture.step(root, parcelable, RelationKind.BINDS, "parcelable-class")
        fixture.step(root, property, RelationKind.REFERENCES, "read")
        fixture.step(root, entity, RelationKind.BINDS, "query-table")
    }
}
