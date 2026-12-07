package io.github.krosstack.kscope.service.map.explorer.flow

import io.github.krosstack.kscope.diagram.flow.FlowStepKind
import io.github.krosstack.kscope.model.RelationKind
import io.github.krosstack.kscope.model.Repository
import io.github.krosstack.kscope.model.RepositoryId
import io.github.krosstack.kscope.service.map.MapJson
import io.github.krosstack.kscope.service.map.WorkspaceMapBuilder
import io.github.krosstack.kscope.service.map.explorer.link.ExplorerChip
import io.github.krosstack.kscope.service.map.explorer.link.RootModuleFixture
import io.github.krosstack.kscope.service.map.explorer.sequence.explorerSequence
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class FlowPageWordsTest {
    @Test
    fun `a root module band keeps the repository apart from the root label`() {
        val fixture = RootModuleFixture()
        val facts = fixture.facts()
        val structure = facts.structure.copy(
            repositories = facts.structure.repositories + Repository(RepositoryId("other"), "Other", null, null),
        )
        val map = WorkspaceMapBuilder(facts.copy(structure = structure)).build()
        val flow = assertNotNull(map.explorerFlow("f:repo//Root.kt", fixture.rootType.id.value))

        assertTrue(FlowBand("root", "repo") in flow.bands)
    }

    @Test
    fun `multi repository flow bands separate repository from module and single repository omits it`() {
        val fixture = FlowAnswersFixture()
        val facts = fixture.world.facts()
        val structure = facts.structure.copy(
            repositories = facts.structure.repositories + Repository(RepositoryId("other"), "Other", null, null),
        )
        val map = WorkspaceMapBuilder(facts.copy(structure = structure)).build()
        val flow = assertNotNull(map.explorerFlow(fixture.node(fixture.root), fixture.root.id.value))

        assertEquals(listOf(FlowBand(":app", "repo"), FlowBand(":one", "repo")), flow.bands)
        val encoded = Json.parseToJsonElement(MapJson.encode(flow)).jsonObject
        encoded.getValue("bands").jsonArray.forEach { band ->
            assertEquals(setOf("label", "repository"), band.jsonObject.keys)
        }
        val single = assertNotNull(fixture.world.map().explorerFlow(fixture.node(fixture.root), fixture.root.id.value))
        val json = Json.parseToJsonElement(MapJson.encode(single)).jsonObject
        json.getValue("bands").jsonArray.forEach { assertFalse("repository" in it.jsonObject) }
    }

    @Test
    fun `state chip counts added boxes once when two starters read the same property`() {
        val fixture = FlowAnswersFixture()
        val other = fixture.world.symbol(":app", "renderAgain", owner = fixture.screen)
        fixture.world.link(other, fixture.root)
        fixture.world.link(other, fixture.state, RelationKind.REFERENCES)
        fixture.world.links[fixture.world.links.lastIndex] = fixture.world.links.last().copy(subKind = "read")
        val map = fixture.world.map()
        val plain = assertNotNull(map.explorerFlow(fixture.node(fixture.root), fixture.root.id.value))
        val state = assertNotNull(map.explorerFlowWithState(fixture.node(fixture.root), fixture.root.id.value))

        assertEquals(listOf(ExplorerChip("state", "+2 state")), plain.chips)
        assertEquals(2, state.boxes.size - plain.boxes.size)
        assertEquals(setOf("state", "read"), state.boxes.filter { it.isState }.map { it.name }.toSet())
        assertEquals(2, state.arrows.count { it.kind == FlowStepKind.READS })
        assertEquals(plain.chips, state.chips)
        val json = Json.parseToJsonElement(MapJson.encode(plain)).jsonObject
        assertEquals(setOf("id", "label"), json.getValue("chips").jsonArray.single().jsonObject.keys)
    }

    @Test
    fun `flow boxes and sequence notes give all outside names beside the existing short text`() {
        val fixture = FlowAnswersFixture()
        val map = fixture.world.map()
        val names = listOf("launch", "put", "close", "flush", "commit")
        val flow = assertNotNull(map.explorerFlow(fixture.node(fixture.root), fixture.root.id.value))
        val box = flow.boxes.single { it.symbol == fixture.write.id.value }
        val sequence = assertNotNull(map.explorerSequence(fixture.node(fixture.root), fixture.root.id.value))
        val note = sequence.steps.single { it.note != null }

        assertEquals(names, box.outsideNames)
        assertEquals("launch, put, close, flush +1", box.outside)
        assertEquals(names, note.outsideNames)
        assertEquals("leaves the project: launch, put, close, flush +1", note.note)
        val encoded = Json.parseToJsonElement(MapJson.encode(box)).jsonObject
        assertEquals(names, encoded.getValue("outsideNames").jsonArray.map { it.jsonPrimitive.content })
        val root = Json.parseToJsonElement(MapJson.encode(flow.boxes.single { it.isSelected })).jsonObject
        assertFalse("outsideNames" in root)
    }
}
