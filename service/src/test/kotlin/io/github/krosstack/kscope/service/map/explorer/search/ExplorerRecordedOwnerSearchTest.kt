package io.github.krosstack.kscope.service.map.explorer.search

import io.github.krosstack.kscope.model.SymbolId
import io.github.krosstack.kscope.model.SymbolOrigin
import io.github.krosstack.kscope.model.Visibility
import io.github.krosstack.kscope.service.map.explorer.ExplorerFixture
import kotlin.test.Test
import kotlin.test.assertEquals

class ExplorerRecordedOwnerSearchTest {
    private val fixture = ExplorerFixture()

    @Test
    fun `search labels use recorded owners including nested types`() {
        val contract = fixture.symbol("Contract", "kotlin.interface")
        val owner = fixture.symbol("Owner", "kotlin.class")
        val nested = fixture.symbol("Nested", "kotlin.class", owner = owner)
        val function = fixture.symbol("run", owner = contract).copy(container = owner.id)
        val nestedFunction = fixture.symbol("runner", owner = contract).copy(container = nested.id)
        val hits = fixture.map(contract, owner, nested, function, nestedFunction)
            .explorerSearch("run").groups.single().hits

        assertEquals(listOf("Owner.run", "Nested.runner"), hits.map { it.label })
    }

    @Test
    fun `private facade function search label has no owner`() {
        val facade = fixture.symbol("SubjectKt", "kotlin.interface")
        val function = fixture.symbol("helper", owner = facade).copy(container = null, visibility = Visibility.PRIVATE)
        val hit = fixture.map(facade, function).explorerSearch("helper").groups.single().hits.single()

        assertEquals("helper", hit.label)
        assertEquals("Function", hit.what)
    }

    @Test
    fun `generated twins match recorded owners despite different descriptor owners`() {
        val contract = fixture.symbol("Contract", "kotlin.interface")
        val owner = fixture.symbol("Owner", "kotlin.class")
        val source = fixture.symbol("run", owner = contract).copy(container = owner.id)
        val generated = fixture.symbol("run", owner = owner).copy(
            declaration = null,
            origin = SymbolOrigin.Generated("sample.codegen", null),
        )
        val hits = fixture.map(contract, owner, source, generated).explorerSearch("run").groups.single().hits

        assertEquals(listOf(source.id.value), hits.map { it.symbol })
        assertEquals("Owner.run", hits.single().label)
    }

    @Test
    fun `distinct recorded owners keep generated declarations with matching descriptor owners`() {
        val contract = fixture.symbol("Contract", "kotlin.interface")
        val owner = fixture.symbol("Owner", "kotlin.class")
        val nested = fixture.symbol("Nested", "kotlin.class", owner = owner)
        val source = fixture.symbol("run", owner = contract).copy(container = owner.id)
        val generated = source.copy(
            id = SymbolId(source.id.value.replace(" main ", " generated ")),
            container = nested.id,
            declaration = null,
            origin = SymbolOrigin.Generated("sample.codegen", null),
        )
        val hits = fixture.map(contract, owner, nested, source, generated).explorerSearch("run").groups.single().hits

        assertEquals(setOf(source.id.value, generated.id.value), hits.map { it.symbol }.toSet())
        assertEquals(setOf("Owner.run", "Nested.run"), hits.map { it.label }.toSet())
    }
}
