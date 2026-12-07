package io.github.krosstack.kscope.service.map.explorer.search

import io.github.krosstack.kscope.model.SymbolId
import io.github.krosstack.kscope.model.SymbolOrigin
import io.github.krosstack.kscope.service.map.WorkspaceMapBuilder
import io.github.krosstack.kscope.service.map.explorer.ExplorerFixture
import io.github.krosstack.kscope.service.map.explorer.ProducerSymbols
import io.github.krosstack.kscope.service.map.moduleOf
import io.github.krosstack.kscope.service.map.sourceSetOf
import io.github.krosstack.kscope.service.map.structureOf
import kotlin.test.Test
import kotlin.test.assertEquals

class ExplorerGeneratedTwinsTest {
    private val fixture = ExplorerFixture()

    @Test
    fun `source property keeps a generated resource accessor with a different package and receiver`() {
        val source = fixture.symbol("priority_low", "kotlin.property")
        val generated = ProducerSymbols(fixture).resources.single { it.name == "priority_low" }
        val hits = fixture.map(source, generated).explorerSearch("priority_low").groups.single().hits

        assertEquals(setOf(source.id.value, generated.id.value), hits.map { it.symbol }.toSet())
    }

    @Test
    fun `generated declarations remain hits when any declaration identity component differs`() {
        val source = fixture.symbol("read")
        val owner = fixture.symbol("Owner", "kotlin.class")
        val descriptors = listOf(
            "other/read().",
            "sample/read(this:String).",
            "sample/read(Int).",
        )
        val generated = descriptors.map { descriptor ->
            source.copy(
                id = SymbolId("kscope gradle ${fixture.module.id.value} generated $descriptor"),
                declaration = null,
                origin = SymbolOrigin.Generated("sample.codegen", null),
            )
        } + source.copy(
            id = SymbolId(source.id.value.replace(" main ", " generated ")),
            declaration = null,
            origin = SymbolOrigin.Generated("sample.codegen", null),
            kind = source.kind.copy(id = "java.method"),
        ) + fixture.symbol("read", owner = owner).copy(
            declaration = null,
            origin = SymbolOrigin.Generated("sample.codegen", null),
        )
        val hits = fixture.map(listOf(source, owner) + generated).explorerSearch("read").groups.single().hits

        assertEquals((listOf(source) + generated).map { it.id.value }.toSet(), hits.map { it.symbol }.toSet())
    }

    @Test
    fun `generated accessor is omitted only for the same complete identity in another source set`() {
        val source = ProducerSymbols(fixture).resources.single { it.name == "priority_low" }
            .copy(declaration = fixture.symbol("priority_low").declaration, origin = SymbolOrigin.Source)
        val generated = source.copy(
            id = SymbolId(source.id.value.replace(" main ", " generated ")),
            declaration = null,
            origin = SymbolOrigin.Generated("compose.res", null),
        )
        val hits = fixture.map(source, generated).explorerSearch("priority_low").groups.single().hits

        assertEquals(listOf(source.id.value), hits.map { it.symbol })
    }

    @Test
    fun `extension properties in the same package keep different receiver types`() {
        val source = ProducerSymbols(fixture).resources.single { it.name == "priority_low" }
            .copy(declaration = fixture.symbol("priority_low").declaration, origin = SymbolOrigin.Source)
        val generated = source.copy(
            id = SymbolId(source.id.value.replace("this:string", "this:Int")),
            declaration = null,
            origin = SymbolOrigin.Generated("compose.res", null),
        )
        val hits = fixture.map(source, generated).explorerSearch("priority_low").groups.single().hits

        assertEquals(setOf(source.id.value, generated.id.value), hits.map { it.symbol }.toSet())
    }

    @Test
    fun `matching declarations from different modules remain separate hits`() {
        val source = fixture.symbol("read")
        val module = moduleOf(":other", "other")
        val main = sourceSetOf(module, "main")
        val generated = source.copy(
            id = SymbolId(source.id.value.replace(fixture.module.id.value, module.id.value)),
            declaration = null,
            scope = source.scope.copy(sourceSet = main.id),
            origin = SymbolOrigin.Generated("sample.codegen", null),
        )
        val facts = fixture.facts(listOf(source, generated)).copy(
            structure = structureOf(listOf(fixture.module, module), listOf(fixture.main, fixture.tests, main)),
        )
        val hits = WorkspaceMapBuilder(facts).build().explorerSearch("read").groups.single().hits

        assertEquals(setOf(source.id.value, generated.id.value), hits.map { it.symbol }.toSet())
    }
}
