package io.github.krosstack.kscope.service.map.explorer.selection

import io.github.krosstack.kscope.model.Repository
import io.github.krosstack.kscope.model.RepositoryId
import io.github.krosstack.kscope.service.map.MapJson
import io.github.krosstack.kscope.service.map.WorkspaceMap
import io.github.krosstack.kscope.service.map.WorkspaceMapBuilder
import io.github.krosstack.kscope.service.map.explorer.ExplorerFixture
import io.github.krosstack.kscope.service.map.sampleFacts
import io.github.krosstack.kscope.service.map.sampleMap
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SelectionPageWordsTest {
    @Test
    fun `only workspaces repositories and libraries can lack tabs in produced trees`() {
        val facts = sampleFacts()
        val structure = facts.structure.copy(
            repositories = facts.structure.repositories + Repository(RepositoryId("other"), "Other", null, null),
        )
        val snapshots = listOf(
            WorkspaceMap.empty("demo"),
            WorkspaceMapBuilder(facts.copy(structure = structure)).build(),
        )
        val emptyKinds = snapshots.flatMap { map ->
            map.explorer.tree.nodes.values.mapNotNull { branch ->
                val selected = assertNotNull(map.explorerSelection(branch.id))
                assertEquals(selected.tabs.isEmpty(), selected.finding != null)
                branch.kind.takeIf { selected.tabs.isEmpty() }
            }
        }.toSet()

        assertEquals(setOf("workspace", "repository", "library"), emptyKinds)
        val fixture = ExplorerFixture()
        val symbols = listOf("kotlin.function", "kotlin.class", "kotlin.parameter", "proto.message")
            .mapIndexed { position, kind -> fixture.symbol("subject$position", kind) }
        val map = fixture.map(symbols)
        symbols.forEach { symbol ->
            val selected = assertNotNull(map.explorerSelection(fixture.fileId, symbol.id.value))
            assertTrue(selected.tabs.any { it.id == "affects" })
            assertNull(selected.finding)
        }
    }

    @Test
    fun `tabs carry their titles and every trail ends with the selected subject`() {
        val fixture = ExplorerFixture()
        val owner = fixture.symbol("Owner", "kotlin.class")
        val member = fixture.symbol("run", owner = owner)
        val map = fixture.map(owner, member)
        val selection = assertNotNull(map.explorerSelection(fixture.fileId, member.id.value))

        assertEquals(
            listOf(
                SelectionTab("flow", "Flow"),
                SelectionTab("sequence", "Sequence"),
                SelectionTab("affects", "What a change affects"),
            ),
            selection.tabs,
        )
        assertEquals(SelectionTrail(fixture.fileId, "run", member.id.value), selection.trail.last())
        assertEquals(SelectionTrail(fixture.fileId, "Owner", owner.id.value), selection.trail.dropLast(1).last())
        assertNull(selection.finding)
        val json = Json.parseToJsonElement(MapJson.encode(selection)).jsonObject
        assertEquals(setOf("id", "title"), json.getValue("tabs").jsonArray.first().jsonObject.keys)
        assertTrue("finding" !in json)
    }

    @Test
    fun `empty workspace and individual library name the selection in their finding`() {
        val workspace = assertNotNull(WorkspaceMap.empty("demo").explorerSelection("w:"))
        val library = assertNotNull(sampleMap().explorerSelection("x:maven:org.jetbrains:annotations:24.0"))

        listOf(workspace, library).forEach { selection ->
            assertEquals(emptyList(), selection.tabs)
            assertEquals(
                "The index describes nothing inside ${selection.subject.title} or around it.",
                selection.finding,
            )
            val last = selection.trail.last()
            assertEquals(selection.node, last.node)
            assertEquals(selection.subject.title, last.label)
            val json = Json.parseToJsonElement(MapJson.encode(selection)).jsonObject
            assertTrue("finding" in json)
        }
    }
}
