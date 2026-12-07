package io.github.krosstack.kscope.service.map.explorer.flow

import io.github.krosstack.kscope.diagram.emit.flow.FlowReading
import io.github.krosstack.kscope.diagram.flow.FlowKind
import io.github.krosstack.kscope.diagram.flow.FlowStepKind
import io.github.krosstack.kscope.diagram.flow.role.Role
import io.github.krosstack.kscope.service.map.MapJson
import io.github.krosstack.kscope.service.map.explorer.RelationsWorld
import io.github.krosstack.kscope.service.map.explorer.key.explorerKey
import io.github.krosstack.kscope.service.map.explorer.selection.explorerSelection
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ExplorerFlowTest {
    @Test
    fun `function picture retains starter implementations callback bands outside words and test double`() {
        val fixture = FlowAnswersFixture()
        val map = fixture.world.map()
        val answer = assertNotNull(map.explorerFlow(fixture.node(fixture.root), fixture.root.id.value))
        val byName = answer.boxes.associateBy { listOfNotNull(it.home, it.name).joinToString(".") }

        assertEquals(FlowKind.DECLARATION, answer.kind)
        assertEquals(listOf(":app", ":one"), answer.bands.map { it.label })
        assertTrue(byName.getValue("Screen.render").isStarter)
        assertTrue(byName.getValue("Model.save").isSelected)
        assertTrue(byName.getValue("Model.onSaved").isPassedOn)
        assertEquals("launch, put, close, flush +1", byName.getValue("Store.write").outside)
        assertEquals("1 implementation in test-support modules", byName.getValue("Contract.save").doubles)
        assertEquals(2, answer.arrows.count { it.kind == FlowStepKind.IMPLEMENTED })
        assertEquals(2, answer.arrows.count { it.words == "implemented by" && it.isDotted })
        assertTrue(answer.arrows.filter { it.kind == FlowStepKind.CALLS }.all { it.words == null })
        assertEquals(FlowReading.title(fixture.flow(map)), answer.title)
        assertEquals(FlowReading.counts(fixture.flow(map)), answer.notes)
        assertEquals(
            listOf("1 test that starts it", "Contract.save: 1 implementation in test-support modules"),
            answer.notes,
        )
        assertFalse(answer.boxes.any { it.home == "Fake" })
        answer.boxes.forEach { box ->
            assertNotNull(map.explorerSelection(assertNotNull(box.node), box.symbol))
        }
    }

    @Test
    fun `type and property have pictures but unsupported missing and mismatched selections do not`() {
        val fixture = FlowAnswersFixture()
        val map = fixture.world.map()

        val type = assertNotNull(map.explorerFlow(fixture.node(fixture.model), fixture.model.id.value))
        assertEquals(FlowKind.TYPE, type.kind)
        assertEquals(
            "Flow of Screen.state",
            assertNotNull(map.explorerFlow(fixture.node(fixture.state), fixture.state.id.value)).title,
        )
        assertNull(map.explorerFlow(fixture.node(fixture.root)))
        assertNull(map.explorerFlow("missing", fixture.root.id.value))
        assertNull(map.explorerFlow(fixture.node(fixture.root), "missing"))
        assertNull(map.explorerFlow(fixture.node(fixture.state), fixture.root.id.value))
    }

    @Test
    fun `returning state is flattened into the picture only when requested`() {
        val fixture = FlowAnswersFixture()
        val map = fixture.world.map()
        val plain = assertNotNull(map.explorerFlow(fixture.node(fixture.root), fixture.root.id.value))
        val state = assertNotNull(map.explorerFlowWithState(fixture.node(fixture.root), fixture.root.id.value))

        assertTrue(plain.boxes.none { it.isState })
        assertFalse(plain.boxes.any { it.symbol == fixture.state.id.value })
        assertEquals(listOf("state", "read"), state.boxes.filter { it.isState }.map { it.name })
        assertEquals(plain.boxes, state.boxes.filter { !it.isState })
        val property = state.boxes.single { it.symbol == fixture.state.id.value }
        assertTrue(state.arrows.any { it.to == property.key && it.kind == FlowStepKind.READS && it.isDotted })
        state.boxes.forEach { box ->
            assertNotNull(map.explorerSelection(assertNotNull(box.node), assertNotNull(box.symbol)))
        }
    }

    @Test
    fun `flow roles use the same serialized names as selection and the explorer key`() {
        val fixture = FlowAnswersFixture()
        val position = fixture.world.symbols.indexOf(fixture.model)
        fixture.world.symbols[position] = fixture.model.copy(
            attributes = mapOf("annotations" to "dagger.hilt.android.lifecycle.HiltViewModel"),
        )
        val map = fixture.world.map()
        val node = fixture.node(fixture.root)
        val answer = assertNotNull(map.explorerFlow(node, fixture.root.id.value))
        val selected = assertNotNull(map.explorerSelection(node, fixture.root.id.value))
        val root = answer.boxes.single { it.isSelected }
        val json = Json.parseToJsonElement(MapJson.encode(answer)).jsonObject.getValue("boxes").jsonArray
            .single { it.jsonObject["isSelected"]?.jsonPrimitive?.content == "true" }.jsonObject

        assertEquals(Role.VIEW_MODEL, root.role)
        assertEquals(selected.subject.role, root.role)
        assertEquals("view-model", json.getValue("role").jsonPrimitive.content)
        val key = map.explorerKey().roles.single { it.role == root.role }
        val keyRole = Json.parseToJsonElement(MapJson.encode(key)).jsonObject.getValue("role").jsonPrimitive.content
        assertEquals("view-model", keyRole)
    }

    @Test
    fun `overload boxes keep the base name and separately serialized distinguishing suffix`() {
        val world = RelationsWorld(listOf(":app"))
        val root = world.symbol(":app", "start")
        val first = world.overload(":app", "parse", "kotlin.String")
        val second = world.overload(":app", "parse", "kotlin.Int")
        world.link(root, first)
        world.link(root, second)
        val answer = assertNotNull(world.map().explorerFlow("f:repo//app/main/start.kt", root.id.value))
        val boxes = answer.boxes.filter { it.name == "parse" }

        assertEquals(setOf("(Int)", "(String)"), boxes.map { it.suffix }.toSet())
        assertEquals(setOf(first.id.value, second.id.value), boxes.map { it.symbol }.toSet())
        val json = Json.parseToJsonElement(MapJson.encode(answer)).jsonObject.getValue("boxes").jsonArray
            .filter { it.jsonObject.getValue("name").jsonPrimitive.content == "parse" }
        assertEquals(setOf("(Int)", "(String)"), json.map { it.jsonObject["suffix"]?.jsonPrimitive?.content }.toSet())
    }
}
