package io.github.krosstack.kscope.service.map.explorer.selection

import io.github.krosstack.kscope.model.RepoPath
import io.github.krosstack.kscope.model.Symbol
import io.github.krosstack.kscope.model.SymbolOrigin
import io.github.krosstack.kscope.service.map.MapJson
import io.github.krosstack.kscope.service.map.WorkspaceMap
import io.github.krosstack.kscope.service.map.WorkspaceMapBuilder
import io.github.krosstack.kscope.service.map.artifactAt
import io.github.krosstack.kscope.service.map.explorer.ExplorerFixture
import io.github.krosstack.kscope.service.map.explorer.search.explorerSearch
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class ExplorerSelectionLinksTest {
    private val fixture = ExplorerFixture()

    @Test
    fun `every answer entry selects its own subject using only its destination fields`() {
        val outer = fixture.symbol("Outer", "kotlin.class")
        val owner = fixture.symbol("Owner", "kotlin.class", line = 2, owner = outer)
        val function = fixture.symbol("run", line = 3, owner = owner)
        val property = fixture.symbol("value", "kotlin.property", line = 4, owner = owner)
        val generated = fixture.symbol("generated", owner = owner).copy(
            declaration = null,
            origin = SymbolOrigin.Generated("sample.codegen", null),
        )
        val symbols = listOf(outer, owner, function, property, generated)
        val map = fixture.map(symbols)
        val hits = listOf("run", "Outer", "Owner", "value", "generated", "Subject", "app").flatMap { query ->
            map.explorerSearch(query).groups.flatMap { it.hits }
        }
        assertEquals(symbols.map { it.id.value }.toSet(), hits.mapNotNull { it.symbol }.toSet())
        assertTrue(hits.any { it.symbol == null })
        hits.forEach { hit ->
            val selected = assertNotNull(map.explorerSelection(hit.node, hit.symbol))
            val expected = symbols.singleOrNull { it.id.value == hit.symbol }?.name ?: hit.label
            assertEquals(expected, selected.subject.title)
            assertEntries(map, selected, symbols)
        }
        val selected = assertNotNull(map.explorerSelection(fixture.fileId, function.id.value))
        assertEquals(listOf("Outer", "Owner"), selected.trail.dropLast(1).takeLast(2).map { it.label })
        assertEquals(owner.id.value, assertNotNull(selected.owner).symbol)
        assertEquals(
            listOf(outer, owner, function, property).map { it.id.value },
            selected.members.orEmpty().map { it.symbol },
        )
    }

    @Test
    fun `trail folders omit symbol while declaration entries carry it`() {
        val owner = fixture.symbol("Owner", "kotlin.class")
        val function = fixture.symbol("run", owner = owner)
        val selected = assertNotNull(fixture.map(owner, function).explorerSelection(fixture.fileId, function.id.value))
        val trail = json(selected).getValue("trail").jsonArray.map { it.jsonObject }

        trail.dropLast(2).forEach { assertTrue("symbol" !in it) }
        assertEquals(owner.id.value, trail.dropLast(1).last().getValue("symbol").jsonPrimitive.content)
        assertEquals(fixture.fileId, trail.last().getValue("node").jsonPrimitive.content)
        assertEquals(function.id.value, trail.last().getValue("symbol").jsonPrimitive.content)
    }

    @Test
    fun `owner destinations use the owning declaration file across files`() {
        val path = "app/src/main/owner/Owner.kt"
        val original = fixture.symbol("Owner", "kotlin.class")
        val location = assertNotNull(original.declaration)
        val owner = original.copy(declaration = location.copy(artifact = location.artifact.copy(path = RepoPath(path))))
        val function = fixture.symbol("run", owner = owner)
        val symbols = listOf(owner, function)
        val facts = fixture.facts(symbols)
        val map = WorkspaceMapBuilder(facts.copy(artifacts = facts.artifacts + artifactAt(path, fixture.main))).build()
        val selected = assertNotNull(map.explorerSelection(fixture.fileId, function.id.value))
        val answer = json(selected)

        assertEquals("f:repo//$path", answer.getValue("owner").jsonObject.getValue("node").jsonPrimitive.content)
        assertEquals("f:repo//$path", selected.trail.dropLast(1).last().node)
        assertEntries(map, selected, symbols)
        assertEntries(map, assertNotNull(map.explorerSelection("f:repo//$path", owner.id.value)), symbols)
    }

    private fun assertEntries(map: WorkspaceMap, selected: ExplorerSelection, symbols: List<Symbol>) {
        val answer = json(selected)
        val trail = answer.getValue("trail").jsonArray.map { it.jsonObject }
        trail.forEach { assertDestination(map, it, it.getValue("label").jsonPrimitive.content) }
        answer["owner"]?.jsonObject?.let { entry ->
            assertDestination(map, entry, entry.getValue("label").jsonPrimitive.content)
        }
        val members = answer["members"]?.jsonArray.orEmpty()
        members.forEach { entry ->
            val member = entry.jsonObject
            val symbol = member.getValue("symbol").jsonPrimitive.content
            assertDestination(map, member, symbols.single { it.id.value == symbol }.name)
        }
    }

    private fun assertDestination(map: WorkspaceMap, entry: JsonObject, title: String) {
        val node = entry.getValue("node").jsonPrimitive.content
        val symbol = entry["symbol"]?.jsonPrimitive?.content
        val selected = assertNotNull(map.explorerSelection(node, symbol), entry.toString())

        assertNotNull(map.explorerSelection(node), "The destination must also be a tree node")
        val expected = if (symbol == null && node == "m:${fixture.module.id.value}") ":app" else title
        assertEquals(expected, selected.subject.title, entry.toString())
        if (symbol != null) assertNotNull(selected.subject.role)
    }

    private fun json(selection: ExplorerSelection): JsonObject =
        Json.parseToJsonElement(MapJson.encode(selection)).jsonObject
}
