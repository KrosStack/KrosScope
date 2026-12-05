package io.github.krosstack.kscope.diagram.flow.walk

import io.github.krosstack.kscope.diagram.flow.FlowContractWorld
import io.github.krosstack.kscope.diagram.flow.FlowRequest
import io.github.krosstack.kscope.diagram.flow.FlowStepKind
import io.github.krosstack.kscope.diagram.flow.role.Role
import io.github.krosstack.kscope.model.NodeRef
import io.github.krosstack.kscope.model.RelationKind
import io.github.krosstack.kscope.model.SymbolId
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

internal class FlowBindingsTest {
    @Test
    fun `a null binding sub kind is native only for a JNI contract identity`() {
        val world = FlowContractWorld()
        val binding = world.fixture.world.relationships.first { it.kind == RelationKind.BINDS }
        val manifest = SymbolId("kscope gradle alpha//:app main android/manifest/activity/Screen.")
        assertEquals(FlowStepKind.NATIVE, binding.stepKind())
        assertNull(binding.copy(from = NodeRef.OfSymbol(manifest)).stepKind())
        assertNull(binding.copy(from = NodeRef.OfSymbol(world.external)).stepKind())
        assertNull(binding.copy(subKind = "future-binding").stepKind())
    }

    @Test
    fun `a query ends at its database entity without following the entity links`() {
        val world = FlowWorld()
        val root = world.function("query", world.type("Dao"))
        val entity = world.type("Record")
        val symbol = world.world.symbols.getValue(entity)
        world.world.symbols[entity] = symbol.copy(attributes = mapOf("annotations" to "androidx.room.Entity"))
        world.step(root, entity, RelationKind.BINDS, "query-table")
        world.call(entity, world.function("hidden"))
        for (mix in 0..2) {
            val flow = world.flow(root, mix)
            val database = flow.boxes.single { it.symbol == entity.value }
            assertEquals(Role.DATABASE, database.role)
            assertFalse(database.isPassedOn)
            assertEquals("QUERIES", flow.arrows.single().how.name)
            assertEquals(1, flow.order.size)
            assertEquals(0, database.moreCalls)
            assertFalse(flow.boxes.any { it.name == "hidden" })
        }
    }

    @Test
    fun `unknown and structural bindings draw nothing and count nowhere`() {
        val ignored = listOf(
            "future-binding",
            "entity",
            "dao",
            "schema-entity",
            "schema-field",
            "exported-schema",
            "target-activity",
            "client",
            "variant-alternative",
            "qualified-name-match",
            "coordinate-match",
            "web-bundle",
        )
        for (subKind in ignored) {
            val world = FlowWorld()
            val root = world.function("root")
            val target = world.function("target")
            world.step(root, target, RelationKind.BINDS, subKind)
            val flow = world.flow(root, request = FlowRequest(root.value, boxes = 1))
            assertEquals(1, flow.boxes.size, subKind)
            assertEquals(0, flow.boxes.single().moreCalls, subKind)
            assertTrue(flow.order.isEmpty(), subKind)
            assertTrue(world.flow(target).boxes.none { it.isStarter }, subKind)
            assertNull(world.world.relationships.single().stepKind(), subKind)
        }
    }

    @Test
    fun `execution bindings name their intended step kind`() {
        val world = FlowContractWorld()
        val expected = mapOf(
            "openapi-route" to (FlowStepKind.SERVES to world.route),
            "native-library" to (FlowStepKind.LOADS to world.library()),
            "implementer" to (FlowStepKind.IMPLEMENTED to world.fixture.type("Binder")),
            "override" to (FlowStepKind.IMPLEMENTED to world.fixture.function("overrideMethod")),
            "parcelable-class" to (FlowStepKind.IMPLEMENTED to world.fixture.type("Parcel", kind = "java.class")),
        )
        for ((subKind, target) in expected) {
            val (how, symbol) = target
            world.fixture.step(world.contract, symbol, RelationKind.BINDS, subKind)
            assertEquals(how, world.fixture.world.relationships.last().stepKind(), subKind)
        }
        val binding = world.fixture.world.relationships.first { it.kind == RelationKind.BINDS }
        assertEquals(FlowStepKind.NATIVE, binding.stepKind())
    }
}
