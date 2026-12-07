package io.github.krosstack.kscope.service.map.explorer.search

import io.github.krosstack.kscope.model.Scope
import io.github.krosstack.kscope.model.SymbolId
import io.github.krosstack.kscope.model.SymbolOrigin
import io.github.krosstack.kscope.model.Visibility
import io.github.krosstack.kscope.service.map.explorer.ExplorerFixture
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ExplorerSearchTest {
    private val fixture = ExplorerFixture()

    @Test
    fun `search ranks exact case then equal name then prefix then contains`() {
        val symbols = listOf("rerun", "runner", "RUN", "run").map { fixture.symbol(it) }
        val hits = fixture.map(symbols).explorerSearch("run").groups.single().hits

        assertEquals(listOf("run", "RUN", "runner", "rerun"), hits.map { it.label })
    }

    @Test
    fun `types precede functions and properties and production precedes tests`() {
        val type = fixture.symbol("Read", "kotlin.class")
        val function = fixture.symbol("Read")
        val property = fixture.symbol("Read", "kotlin.property")
        val test = fixture.symbol("Read", "kotlin.interface").copy(
            id = SymbolId(type.id.value.replace(" main ", " checks ")),
            scope = Scope(sourceSet = fixture.tests.id),
        )
        val hits = fixture.map(property, function, test, type).explorerSearch("Read").groups.single().hits

        assertEquals(listOf(type, test, function, property).map { it.id.value }, hits.map { it.symbol })
    }

    @Test
    fun `search omits generated twins locals parameters enum entries and generated fields`() {
        val source = fixture.symbol("read")
        val generated = source.copy(
            id = SymbolId(source.id.value.replace(" main ", " generated ")),
            declaration = null,
            origin = SymbolOrigin.Generated("sample.codegen", null),
        )
        val excluded = listOf("kotlin.parameter", "kotlin.enum-entry", "java.field").map { kind ->
            fixture.symbol("read", kind).copy(origin = SymbolOrigin.Generated("sample.codegen", null))
        } + fixture.symbol("readLocal").copy(visibility = Visibility.LOCAL)
        val map = fixture.map(listOf(source, generated) + excluded)
        val hits = map.explorerSearch("read").groups.single().hits

        assertEquals(listOf(source.id.value), hits.map { it.symbol })
    }

    @Test
    fun `blank searches have no groups and queries are cut at two hundred characters`() {
        val name = "x".repeat(200)
        val map = fixture.map(fixture.symbol(name))

        assertTrue(map.explorerSearch("  ").groups.isEmpty())
        assertEquals(map.explorerSearch(name), map.explorerSearch(name + "absent"))
    }

    @Test
    fun `file module and code groups have fixed limits and order`() {
        val symbols = (1..20).map { fixture.symbol("Subject$it") }
        val groups = fixture.map(symbols).explorerSearch("Subject").groups

        assertEquals(listOf("Code", "Files"), groups.map { it.title })
        assertEquals(6, groups.first().hits.size)
        assertTrue(groups.last().hits.all { it.what == "File" && it.icon == "file" })
        assertFalse(fixture.map().explorerSearch("app").groups.single().hits.any { it.symbol != null })
    }
}
