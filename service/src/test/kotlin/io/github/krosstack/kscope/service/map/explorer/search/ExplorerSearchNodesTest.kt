package io.github.krosstack.kscope.service.map.explorer.search

import io.github.krosstack.kscope.model.Repository
import io.github.krosstack.kscope.model.RepositoryId
import io.github.krosstack.kscope.service.map.MapJson
import io.github.krosstack.kscope.service.map.WorkspaceMapBuilder
import io.github.krosstack.kscope.service.map.moduleOf
import io.github.krosstack.kscope.service.map.sampleFacts
import io.github.krosstack.kscope.service.map.structureOf
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ExplorerSearchNodesTest {
    @Test
    fun `modules folders and repositories are named in a word and placed by their path`() {
        val modules = listOf(moduleOf(":feature:x:api", "feature/x/api"), moduleOf(":other", "other"))
        val structure = structureOf(modules, emptyList())
        val facts = sampleFacts().copy(
            structure = structure.copy(
                repositories = structure.repositories + Repository(RepositoryId("xrepo"), "xrepo", null, null),
            ),
            artifacts = emptyList(),
            symbols = emptyList(),
            relationships = emptyList(),
        )
        val hits = WorkspaceMapBuilder(facts).build().explorerSearch("x").groups.single().hits

        assertEquals(setOf("Repository", "Module", "Folder"), hits.map { it.what }.toSet())
        assertEquals(hits.size, hits.map { it.node }.toSet().size)
        assertTrue(hits.first { it.what == "Folder" }.where?.endsWith("feature / x") == true)
        val repository = hits.first { it.what == "Repository" }
        assertNull(repository.where)
        assertFalse(Json.parseToJsonElement(MapJson.encode(repository)).jsonObject.containsKey("where"))
        assertEquals("module", hits.first { it.what == "Module" }.icon)
    }
}
