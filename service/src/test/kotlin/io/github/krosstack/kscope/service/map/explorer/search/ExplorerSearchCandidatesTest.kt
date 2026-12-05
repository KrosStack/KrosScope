package io.github.krosstack.kscope.service.map.explorer.search

import io.github.krosstack.kscope.model.ArtifactCategory
import io.github.krosstack.kscope.model.ArtifactType
import io.github.krosstack.kscope.model.SymbolCategory
import io.github.krosstack.kscope.model.SymbolId
import io.github.krosstack.kscope.model.SymbolOrigin
import io.github.krosstack.kscope.service.map.WorkspaceMapBuilder
import io.github.krosstack.kscope.service.map.artifactAt
import io.github.krosstack.kscope.service.map.explorer.ExplorerFixture
import io.github.krosstack.kscope.service.map.moduleOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ExplorerSearchCandidatesTest {
    private val fixture = ExplorerFixture()

    @Test
    fun `hits that read alike show their parameter types and the owner`() {
        val owner = fixture.symbol("Subject", "kotlin.class")
        val function = fixture.symbol("read", owner = owner)
        val text = function.copy(id = SymbolId(function.id.value.replace("read()", "read(kotlin.String)")))
        val number = function.copy(id = SymbolId(function.id.value.replace("read()", "read(kotlin.Int)")))
        val hits = fixture.map(owner, text, number).explorerSearch("read").groups.single().hits

        assertEquals(setOf("Subject.read(String)", "Subject.read(Int)"), hits.map { it.label }.toSet())
        assertTrue(hits.all { it.where == ":app, Subject.kt:1" && it.node == fixture.fileId })
    }

    @Test
    fun `native and generated functions and properties can be selected from search`() {
        val native = fixture.symbol("nativeRead", "jni.native-function")
        val function = fixture.symbol("generatedRead").copy(
            declaration = null,
            origin = SymbolOrigin.Generated("sample.codegen", null),
        )
        val property = fixture.symbol("generatedProperty", "kotlin.property").copy(
            declaration = null,
            origin = SymbolOrigin.Generated("sample.codegen", null),
        )
        val map = fixture.map(native, function, property)
        val nativeHit = map.explorerSearch("nativeRead").groups.single().hits.single()
        val generatedHits = map.explorerSearch("generated").groups.single().hits

        assertEquals("Generated or native", nativeHit.what)
        assertEquals(2, generatedHits.size)
        assertTrue(generatedHits.all { it.node == "m:repo//:app" && it.where == ":app, generated" })
    }

    @Test
    fun `files and modules use bounded results with prefix matches before later matches`() {
        val modules = (1..10).map { moduleOf(":match$it", "match$it") }
        val files = (1..10).map {
            artifactAt("match$it.txt").copy(type = ArtifactType("text", ArtifactCategory.DOCUMENTATION))
        }
        val facts = fixture.facts(emptyList()).let {
            it.copy(structure = it.structure.copy(modules = modules, sourceSets = emptyList()), artifacts = files)
        }
        val groups = WorkspaceMapBuilder(facts).build().explorerSearch("match").groups

        assertEquals(listOf("Files", "Modules"), groups.map { it.title })
        assertEquals(listOf(6, 6), groups.map { it.hits.size })
        assertEquals("match1.txt", groups.first().hits.first().label)
        assertEquals(":match1", groups.last().hits.first().label)
    }

    @Test
    fun `name ordering is ordinal ignoring case rather than language collation`() {
        val hits = fixture.map(fixture.symbol("\u00E4Read"), fixture.symbol("zRead"))
            .explorerSearch("Read").groups.single().hits

        assertEquals(listOf("zRead", "\u00E4Read"), hits.map { it.label })
    }

    @Test
    fun `callable kinds are searchable but schema columns resources and catalog entries are not`() {
        val owner = fixture.symbol("Database", "kotlin.class").copy(
            attributes = mapOf("annotations" to "androidx.room.Dao"),
        )
        val callable = fixture.symbol("query", owner = owner)
        val categories = listOf(SymbolCategory.SCHEMA, SymbolCategory.RESOURCE, SymbolCategory.BUILD)
        val excluded = categories.map { category ->
            val symbol = fixture.symbol("query${category.name}")
            symbol.copy(kind = symbol.kind.copy(category = category))
        }
        val hits = fixture.map(listOf(owner, callable) + excluded).explorerSearch("query").groups.single().hits

        assertEquals(listOf(callable.id.value), hits.map { it.symbol })
        assertEquals("Database access", hits.single().what)
    }
}
