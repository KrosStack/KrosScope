package io.github.krosstack.kscope.service.map.explorer.selection

import io.github.krosstack.kscope.diagram.flow.FlowKind
import io.github.krosstack.kscope.diagram.flow.flowKind
import io.github.krosstack.kscope.model.SymbolCategory
import io.github.krosstack.kscope.model.SymbolKind
import io.github.krosstack.kscope.service.map.explorer.ExplorerFixture
import io.github.krosstack.kscope.service.map.explorer.ProducerSymbols
import io.github.krosstack.kscope.service.map.explorer.flow.explorerFlow
import io.github.krosstack.kscope.service.map.explorer.sequence.explorerSequence
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

class FlowAnswerTabsTest {
    @Test
    fun `every producer declaration offers exactly the flow pictures that the public rule permits`() {
        val fixture = ExplorerFixture()
        val symbols = ProducerSymbols(fixture).all + listOf(
            fixture.symbol("initialize", "kotlin.initializer"),
            fixture.symbol("initializeJava", "java.initializer"),
            fixture.symbol("nativeLibrary").copy(kind = SymbolKind("cmake.library", SymbolCategory.BUILD)),
            fixture.symbol("buildTask").copy(kind = SymbolKind("gradle.task", SymbolCategory.BUILD)),
        )
        val map = fixture.map(symbols)

        map.explorer.declarations.all.forEach { declaration ->
            val node = assertNotNull(declaration.branch).id
            val symbol = declaration.symbol
            val tabs = assertNotNull(map.explorerSelection(node, symbol.id.value)).tabs.map { it.id }
            val kind = flowKind(symbol)
            assertEquals(kind != null, "flow" in tabs, symbol.kind.id)
            assertEquals(kind == FlowKind.DECLARATION, "sequence" in tabs, symbol.kind.id)
            assertEquals(kind != null, map.explorerFlow(node, symbol.id.value) != null, symbol.kind.id)
            assertEquals(
                kind == FlowKind.DECLARATION,
                map.explorerSequence(node, symbol.id.value) != null,
                symbol.kind.id,
            )
        }
    }
}
