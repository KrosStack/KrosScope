package io.github.krosstack.kscope.service.map.explorer.key

import io.github.krosstack.kscope.service.map.MapJson
import io.github.krosstack.kscope.service.map.explorer.affects.AffectsAnswer
import io.github.krosstack.kscope.service.map.explorer.affects.AffectsFixture
import io.github.krosstack.kscope.service.map.explorer.flow.FlowAnswersFixture
import io.github.krosstack.kscope.service.map.explorer.flow.explorerFlowWithState
import io.github.krosstack.kscope.service.map.explorer.hierarchy.explorerHierarchy
import io.github.krosstack.kscope.service.map.explorer.inside.explorerInside
import io.github.krosstack.kscope.service.map.explorer.inside.pair.explorerInsidePair
import io.github.krosstack.kscope.service.map.explorer.sequence.explorerSequence
import io.github.krosstack.kscope.service.map.explorer.task.TaskAnswer
import io.github.krosstack.kscope.service.map.explorer.task.TaskFixture
import io.github.krosstack.kscope.service.map.explorer.tree.explorerKinds
import io.github.krosstack.kscope.service.map.explorer.tree.explorerTree
import io.github.krosstack.kscope.service.map.explorer.uses.LibraryUsesFixture
import io.github.krosstack.kscope.service.map.explorer.uses.explorerUses
import io.github.krosstack.kscope.service.map.sampleMap
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class PictureShapesTest {
    private val key = sampleMap().explorerKey()

    @Test
    fun `inside boxes tree rows and pair ends emit named icons`() {
        val map = sampleMap()
        map.explorer.tree.nodes.values.forEach { branch ->
            val inside = assertNotNull(map.explorerInside(branch.id))
            (inside.boxes + inside.loose).forEach { assertShape(json(it), "inside") }
            inside.others.forEach { assertShape(json(it), "inside") }
            inside.arrows.forEach { arrow ->
                val pair = assertNotNull(map.explorerInsidePair(branch.id, arrow.from, arrow.to))
                pair.rows.forEach { row ->
                    assertShape(json(row.from), "inside")
                    assertShape(json(row.to), "inside")
                }
            }
        }
        val tree = json(map.explorerTree()).getValue("root").jsonObject
        assertTree(tree)
    }

    @Test
    fun `uses library rows and hierarchy outside boxes have a named library icon`() {
        val fixture = LibraryUsesFixture()
        val map = fixture.map()
        val symbol = fixture.worker.id.value
        val uses = assertNotNull(map.explorerUses("m:repo//:app", symbol))
        (uses.usedBy.groups + uses.uses.groups).flatMap { it.rows }.forEach { assertShape(json(it), "uses") }
        val hierarchy = assertNotNull(map.explorerHierarchy(symbol))
        (hierarchy.above.boxes + hierarchy.below.boxes + hierarchy.here).forEach {
            assertShape(json(it), "hierarchy")
        }
        val overrides = hierarchy.overrides + hierarchy.overriding
        overrides.forEach { row ->
            assertShape(json(row), "hierarchy")
            row.others.forEach { assertShape(json(it), "hierarchy") }
        }
        assertTrue(hierarchy.above.boxes.any { it.icon == "library" })
    }

    @Test
    fun `flow boxes sequence lifelines messages and outside notes emit named roles or icons`() {
        val fixture = FlowAnswersFixture()
        val map = fixture.world.map()
        val node = fixture.node(fixture.root)
        val symbol = fixture.root.id.value
        val flow = assertNotNull(map.explorerFlowWithState(node, symbol))
        val sequence = assertNotNull(map.explorerSequence(node, symbol))

        flow.boxes.forEach { assertShape(json(it), "flow") }
        sequence.participants.forEach { assertShape(json(it), "sequence") }
        sequence.steps.forEach { assertShape(json(it), "sequence") }
        assertTrue(sequence.steps.any { it.icon == "library" })
    }

    @Test
    fun `task and affects file rows and task declarations emit named shapes`() {
        val task = TaskFixture()
        val tasks = TaskAnswer(task.map.explorer).of(task.result())
        (tasks.groups + tasks.tests).flatMap { it.rows }.forEach { row ->
            assertShape(json(row), "tasks")
            row.declarations.forEach { assertShape(json(it), "tasks") }
        }
        val affects = AffectsFixture()
        val answer = assertNotNull(
            AffectsAnswer(affects.map.explorer, affects.selection()).of(
                affects.result(listOf(affects.entry(affects.first), affects.entry(affects.test))),
            ),
        )
        (answer.groups + answer.tests).flatMap { it.rows }.forEach { assertShape(json(it), "affects") }
    }

    private fun assertShape(row: JsonObject, picture: String) {
        val role = row["role"]?.jsonPrimitive?.content
        val icon = row["icon"]?.jsonPrimitive?.content
        val roles = Json.parseToJsonElement(MapJson.encode(key)).jsonObject.getValue("roles").jsonArray
            .map { it.jsonObject.getValue("role").jsonPrimitive.content }

        assertTrue(role != null || icon != null, row.toString())
        if (role != null) assertTrue(role in roles, role)
        if (icon != null) assertTrue(key.pictures.getValue(picture).any { it.id == icon }, icon)
    }

    private fun assertTree(node: JsonObject) {
        val icon = node.getValue("icon").jsonPrimitive.content
        assertEquals(node.getValue("kind").jsonPrimitive.content, icon)
        assertTrue(icon in explorerKinds, icon)
        node["children"]?.jsonArray.orEmpty().forEach { assertTree(it.jsonObject) }
    }

    private inline fun <reified T> json(value: T): JsonObject =
        Json.parseToJsonElement(MapJson.encode(value)).jsonObject
}
