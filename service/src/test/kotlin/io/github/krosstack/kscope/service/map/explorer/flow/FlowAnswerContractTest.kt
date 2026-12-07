package io.github.krosstack.kscope.service.map.explorer.flow

import io.github.krosstack.kscope.diagram.emit.flow.FlowReading
import io.github.krosstack.kscope.diagram.flow.FlowStepKind
import io.github.krosstack.kscope.diagram.flow.role.Role
import io.github.krosstack.kscope.model.Scope
import io.github.krosstack.kscope.model.Symbol
import io.github.krosstack.kscope.model.SymbolDescriptor
import io.github.krosstack.kscope.model.SymbolEcosystem
import io.github.krosstack.kscope.model.SymbolIdentity
import io.github.krosstack.kscope.model.SymbolOrigin
import io.github.krosstack.kscope.service.map.MapJson
import io.github.krosstack.kscope.service.map.WorkspaceMapBuilder
import io.github.krosstack.kscope.service.map.explorer.RelationsWorld
import io.github.krosstack.kscope.service.map.explorer.sequence.ExplorerSequence
import io.github.krosstack.kscope.service.map.explorer.sequence.explorerSequence
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class FlowAnswerContractTest {
    @Test
    fun `flow and sequence bytes are identical for three orders of stored links`() {
        val fixture = FlowAnswersFixture()
        val facts = fixture.world.facts()
        val links = facts.relationships
        val orders = listOf(links, links.reversed(), links.drop(3) + links.take(3))
        val answers = orders.map { order ->
            val map = WorkspaceMapBuilder(facts.copy(relationships = order)).build()
            val node = fixture.node(fixture.root)
            val symbol = fixture.root.id.value
            listOf(
                MapJson.encode(assertNotNull(map.explorerFlow(node, symbol))),
                MapJson.encode(assertNotNull(map.explorerFlowWithState(node, symbol))),
                MapJson.encode(assertNotNull(map.explorerSequence(node, symbol))),
            )
        }

        assertEquals(answers[0], answers[1])
        assertEquals(answers[0], answers[2])
    }

    @Test
    fun `default box cap reports exact undrawn calls with command title and notes`() {
        val world = RelationsWorld(listOf(":app"))
        val root = world.symbol(":app", "start")
        repeat(28) { world.link(root, world.symbol(":app", "call$it")) }
        val map = world.map()
        val answer = assertNotNull(map.explorerFlow("f:repo//app/main/start.kt", root.id.value))

        assertEquals(26, answer.boxes.size)
        assertEquals(25, answer.arrows.size)
        assertEquals("+3 calls", answer.boxes.single { it.isSelected }.more)
        assertEquals("Flow of start.kt.start: 26 boxes, 3 calls not drawn", answer.title)
        assertEquals(listOf("3 calls not drawn"), answer.notes)
    }

    @Test
    fun `unplaced generated and library declarations have no selectable box or message place`() {
        val world = RelationsWorld(listOf(":app"))
        val root = world.symbol(":app", "start")
        val generated = world.symbol(":app", "generated")
        val library = librarySymbol(world)
        world.link(root, generated)
        world.link(root, library)
        val facts = world.facts()
        val symbols = facts.symbols.map { symbol ->
            when (symbol) {
                generated -> symbol.copy(
                    declaration = null,
                    scope = Scope(),
                    origin = SymbolOrigin.Generated("schema", null),
                )

                library -> symbol.copy(declaration = null, scope = Scope(), origin = SymbolOrigin.Library(null))

                else -> symbol
            }
        }
        val map = WorkspaceMapBuilder(facts.copy(symbols = symbols)).build()
        val node = "f:repo//app/main/start.kt"
        val flow = assertNotNull(map.explorerFlow(node, root.id.value))
        val sequence = assertNotNull(map.explorerSequence(node, root.id.value))

        listOf("generated", "library").forEach { name ->
            val box = flow.boxes.single { it.name == name }
            assertNull(box.node)
            assertNull(box.symbol)
            val step = sequence.steps.single { it.text == name }
            assertNull(step.node)
            assertNull(step.symbol)
            val participant = sequence.participants.single { it.key == step.to }
            assertNull(participant.node)
            assertNull(participant.symbol)
        }
    }

    @Test
    fun `library participant has the library icon and no role while generated code keeps its role`() {
        val world = RelationsWorld(listOf(":app"))
        val root = world.symbol(":app", "start")
        val generated = world.symbol(":app", "generated")
        val library = librarySymbol(world)
        world.link(root, generated)
        world.link(root, library)
        val facts = world.facts()
        val symbols = facts.symbols.map { symbol ->
            when (symbol) {
                generated -> symbol.copy(
                    declaration = null,
                    scope = Scope(),
                    origin = SymbolOrigin.Generated("schema", null),
                )

                library -> symbol.copy(declaration = null, scope = Scope(), origin = SymbolOrigin.Library(null))

                else -> symbol
            }
        }
        val map = WorkspaceMapBuilder(facts.copy(symbols = symbols)).build()
        val sequence = assertNotNull(map.explorerSequence("f:repo//app/main/start.kt", root.id.value))
        val flow = assertNotNull(map.explorerFlow("f:repo//app/main/start.kt", root.id.value))
        assertEquals(Role.FUNCTION, flow.boxes.single { it.name == "library" }.role)

        val participants = sequence.participants.associateBy { it.key }
        val libraryParticipant = participants.getValue(target(sequence, "library"))
        val generatedParticipant = participants.getValue(target(sequence, "generated"))

        assertNull(libraryParticipant.role)
        assertEquals("library", libraryParticipant.icon)
        assertEquals(Role.GENERATED, generatedParticipant.role)
        assertNull(generatedParticipant.icon)
    }

    @Test
    fun `flow JSON uses picture fields and omits defaults and walk internals`() {
        val fixture = FlowAnswersFixture()
        val map = fixture.world.map()
        val answer = assertNotNull(map.explorerFlow(fixture.node(fixture.root), fixture.root.id.value))
        val json = Json.parseToJsonElement(MapJson.encode(answer)).jsonObject
        val root = json.getValue("boxes").jsonArray.single {
            it.jsonObject["isSelected"]?.jsonPrimitive?.content == "true"
        }.jsonObject
        val call = json.getValue("arrows").jsonArray.first {
            it.jsonObject.getValue("kind").jsonPrimitive.content == "calls"
        }.jsonObject

        assertEquals(setOf("kind", "title", "bands", "boxes", "arrows", "notes", "chips"), json.keys)
        assertEquals("declaration", json.getValue("kind").jsonPrimitive.content)
        assertEquals(setOf("label"), json.getValue("bands").jsonArray.first().jsonObject.keys)
        assertEquals(
            setOf("key", "name", "role", "band", "row", "depth", "node", "symbol", "home", "isSelected"),
            root.keys,
        )
        assertEquals("function", root.getValue("role").jsonPrimitive.content)
        assertEquals(setOf("from", "to", "kind"), call.keys)
        assertEquals(FlowStepKind.CALLS, answer.arrows.first { it.words == null }.kind)
        assertEquals(FlowReading.counts(fixture.flow(map)), answer.notes)
        assertTrue(json.getValue("boxes").jsonArray.all { "proof" !in it.jsonObject })
    }

    private fun target(sequence: ExplorerSequence, text: String): String =
        assertNotNull(sequence.steps.single { it.text == text }.to)

    private fun librarySymbol(world: RelationsWorld): Symbol {
        val descriptor = SymbolDescriptor().namespace("external").type("Library")
        val owner = SymbolIdentity.library(SymbolEcosystem.JDK, null, descriptor).toSymbolId()
        val id = SymbolIdentity.library(SymbolEcosystem.JDK, null, descriptor.method("library")).toSymbolId()
        val symbol = world.symbol(":app", "library").copy(id = id, container = owner)
        world.symbols[world.symbols.lastIndex] = symbol
        return symbol
    }
}
