package io.github.krosstack.kscope.diagram.flow.walk

import io.github.krosstack.kscope.diagram.DiagramBuilder
import io.github.krosstack.kscope.diagram.fixture.dependsOn
import io.github.krosstack.kscope.diagram.flow.FlowRequest
import io.github.krosstack.kscope.diagram.flow.FlowResult
import io.github.krosstack.kscope.diagram.flow.FlowStepKind
import io.github.krosstack.kscope.model.Certainty
import io.github.krosstack.kscope.model.EvidenceClass
import io.github.krosstack.kscope.model.ModuleId
import io.github.krosstack.kscope.model.NodeRef
import io.github.krosstack.kscope.model.ParsedSymbolId
import io.github.krosstack.kscope.model.RelationKind
import io.github.krosstack.kscope.model.Scope
import io.github.krosstack.kscope.model.SourceSet
import io.github.krosstack.kscope.model.SourceSetId
import io.github.krosstack.kscope.model.SourceSetRole
import io.github.krosstack.kscope.model.SymbolFlag
import io.github.krosstack.kscope.model.SymbolIdentity
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

internal class FlowImplementationsTest {
    @Test
    fun `test source scopes identities and flags exclude doubles inside production modules`() {
        for (marker in listOf("scope", "identity", "flag")) {
            val world = FlowWorld()
            val root = world.function("load", world.type("Repository"))
            val fake = world.function("load", world.type("Fake"))
            val original = world.world.symbols.getValue(fake)
            val sourceSet = addTestSource(world)
            val identity = (fake.identity() as ParsedSymbolId.Valid).identity
            val id = if (marker == "identity") {
                SymbolIdentity.workspace(ModuleId(identity.unit), "test", identity.descriptor).toSymbolId()
            } else {
                fake
            }
            world.world.symbols[id] = original.copy(
                id = id,
                scope = if (marker == "scope") Scope(sourceSet = sourceSet) else Scope(),
                flags = if (marker == "flag") setOf(SymbolFlag.TEST) else emptySet(),
            )
            world.step(id, root, RelationKind.OVERRIDES)
            world.call(id, world.function("hidden"))
            val graph = FlowGraph(world.world)
            val flow = (DiagramBuilder(graph).flow(FlowRequest(root.value)) as FlowResult.Built).flow
            assertEquals(1, flow.boxes.size, marker)
            assertEquals(1, flow.boxes.single().testDoubles, marker)
            assertEquals(1, graph.count("symbol:${id.value}"), marker)
            assertEquals(0, graph.count("outgoing:${id.value}"), marker)
        }
    }

    @Test
    fun `interface implementations in test support modules are counted without boxes`() {
        val world = FlowWorld()
        val contract = world.type("Repository", kind = "kotlin.interface")
        val root = world.function("load", contract)
        val real = world.function("load", world.type("Real", module = "storage"))
        val fake = world.function("load", world.type("Fake", module = "doubles"))
        world.step(real, root, RelationKind.OVERRIDES)
        world.step(fake, root, RelationKind.OVERRIDES)
        world.world.dependsOn(
            ModuleId("alpha//:app"),
            NodeRef.OfModule(ModuleId("alpha//:doubles")),
            configuration = "testImplementation",
        )
        val graph = FlowGraph(world.world)
        val flow = (DiagramBuilder(graph).flow(FlowRequest(root.value)) as FlowResult.Built).flow
        assertEquals(2, flow.boxes.size)
        assertEquals(1, flow.boxes.first().testDoubles)
        assertEquals(FlowStepKind.IMPLEMENTED, flow.arrows.single().how)
        assertFalse(flow.boxes.any { it.symbol == fake.value })
        assertEquals(1, graph.count("relationships:depends-on"))
    }

    @Test
    fun `an open class function leads to an anonymous override and its override`() {
        val world = FlowWorld()
        val root = world.function("load", world.type("Base"))
        val middle = world.function("load", world.type("Middle"))
        val end = world.function("load", world.type("End"))
        world.step(middle, root, RelationKind.OVERRIDES, "anonymous")
        world.step(end, middle, RelationKind.OVERRIDES)
        val flow = world.flow(root)
        assertEquals(3, flow.boxes.size)
        assertEquals(listOf(FlowStepKind.IMPLEMENTED, FlowStepKind.IMPLEMENTED), flow.arrows.map { it.how })
    }

    @Test
    fun `a flow without overrides does not read the dependency kind`() {
        val world = FlowWorld()
        val root = world.function("alone")
        val graph = FlowGraph(world.world)
        DiagramBuilder(graph).flow(FlowRequest(root.value))
        assertEquals(0, graph.count("relationships:"))
    }

    private fun addTestSource(world: FlowWorld): SourceSetId {
        val id = SourceSetId("alpha//:app@test")
        world.world.sourceSets += SourceSet(
            id,
            ModuleId("alpha//:app"),
            "test",
            SourceSetRole.UNIT_TEST,
            emptyList(),
            emptyList(),
            emptyList(),
            emptyList(),
            EvidenceClass.BUILD_MODEL,
            Certainty.EXACT,
        )
        return id
    }
}
