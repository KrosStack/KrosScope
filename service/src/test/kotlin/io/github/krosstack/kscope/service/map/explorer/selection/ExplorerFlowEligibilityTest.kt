package io.github.krosstack.kscope.service.map.explorer.selection

import io.github.krosstack.kscope.model.SymbolCategory
import io.github.krosstack.kscope.model.SymbolDescriptor
import io.github.krosstack.kscope.model.SymbolIdentity
import io.github.krosstack.kscope.model.SymbolKind
import io.github.krosstack.kscope.service.map.explorer.ExplorerFixture
import io.github.krosstack.kscope.service.map.explorer.ProducerSymbols
import kotlin.test.Test
import kotlin.test.assertEquals

class ExplorerFlowEligibilityTest {
    private val fixture = ExplorerFixture()
    private val producers = ProducerSymbols(fixture)

    @Test
    fun `constructors parameters enum entries schemas and resources have no flow tabs`() {
        val constructors = producers.kotlin.filter { it.kind.id == "kotlin.constructor" }
        val symbols = constructors + listOf(
            fixture.symbol("<init>", "java.constructor"),
            fixture.symbol("value", "kotlin.parameter"),
            fixture.symbol("value", "java.parameter"),
        ) + producers.java.filter { it.kind.id == "java.enum-constant" } + producers.proto + producers.sql +
            producers.resources.filter { it.kind.category == SymbolCategory.RESOURCE }
        val map = fixture.map(symbols)

        symbols.forEach { symbol ->
            assertEquals(
                listOf("affects"),
                checkNotNull(map.explorerSelection(fixture.fileId, symbol.id.value)).tabs.map { it.id },
            )
        }
    }

    @Test
    fun `producer contract categories offer flow and sequence without a fixed list of kind ids`() {
        val descriptor = SymbolDescriptor().namespace("aidl").namespace("sample").type("Bridge").method("read")
        val contract = fixture.symbol("read").copy(
            id = SymbolIdentity.workspace(fixture.module.id, fixture.main.name, descriptor).toSymbolId(),
            kind = SymbolKind("aidl.method", SymbolCategory.CONTRACT),
        )
        val map = fixture.map(contract)

        assertEquals(
            listOf("flow", "sequence", "affects"),
            checkNotNull(map.explorerSelection(fixture.fileId, contract.id.value)).tabs.map { it.id },
        )
    }
}
