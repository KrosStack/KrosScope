package io.github.krosstack.kscope.service.map.explorer.selection

import io.github.krosstack.kscope.model.RelationKind
import io.github.krosstack.kscope.model.SymbolCategory
import io.github.krosstack.kscope.service.map.WorkspaceMapBuilder
import io.github.krosstack.kscope.service.map.edge
import io.github.krosstack.kscope.service.map.explorer.ExplorerFixture
import io.github.krosstack.kscope.service.map.explorer.ProducerSymbols
import io.github.krosstack.kscope.service.map.sym
import kotlin.test.Test
import kotlin.test.assertEquals

class ExplorerProducerTabsTest {
    private val fixture = ExplorerFixture()
    private val producers = ProducerSymbols(fixture)

    @Test
    fun `producer types functions and properties keep their tabs including generated declarations`() {
        val symbols = producers.kotlin + producers.java + producers.resources.filter { it.declaration == null }
        val map = fixture.map(producers.all)

        symbols.filter { it.kind.id != "java.enum-constant" }.forEach { symbol ->
            val expected = when {
                symbol.kind.id in setOf("kotlin.constructor", "java.constructor") -> listOf("affects")
                symbol.kind.category == SymbolCategory.TYPE -> listOf("flow", "affects")
                else -> listOf("flow", "sequence", "affects")
            }
            val node = if (symbol.declaration == null) "m:repo//:app" else fixture.fileId
            assertEquals(
                expected,
                checkNotNull(map.explorerSelection(node, symbol.id.value)).tabs.map { it.id },
                symbol.kind.id,
            )
        }
    }

    @Test
    fun `native contracts routes and spec operations offer flow and sequence without links`() {
        val symbols = producers.contracts + producers.openApi.filter { it.kind.id == "openapi.operation" }
        val map = fixture.map(producers.all)

        symbols.forEach { symbol ->
            assertEquals(SymbolCategory.CONTRACT, symbol.kind.category)
            val node = if (symbol.declaration == null) "m:repo//:app" else fixture.fileId
            assertEquals(
                listOf("flow", "sequence", "affects"),
                checkNotNull(map.explorerSelection(node, symbol.id.value)).tabs.map { it.id },
                symbol.kind.id,
            )
        }
    }

    @Test
    fun `bound and generated flow declarations offer no uses because binds and generates are not uses`() {
        val jni = producers.contracts.single { it.kind.id == "jni.function" }
        val native = producers.contracts.single { it.kind.id == "jni.native-function" }
        val route = producers.contracts.single { it.kind.id == "ktor.route" }
        val operation = producers.openApi.single { it.kind.id == "openapi.operation" }
        val external = producers.kotlin.single { it.name == "native" }
        val links = listOf(
            edge(sym(external.id.value), sym(jni.id.value), RelationKind.GENERATES),
            edge(sym(jni.id.value), sym(native.id.value), RelationKind.BINDS),
            edge(sym(operation.id.value), sym(route.id.value), RelationKind.BINDS),
        )
        val map = WorkspaceMapBuilder(fixture.facts(producers.all).copy(relationships = links)).build()

        listOf(jni, native, route, operation, external).forEach { symbol ->
            val node = if (symbol.declaration == null) "m:repo//:app" else fixture.fileId
            assertEquals(
                listOf("flow", "sequence", "affects"),
                checkNotNull(map.explorerSelection(node, symbol.id.value)).tabs.map { it.id },
                symbol.kind.id,
            )
        }
    }

    @Test
    fun `schema and resource declarations are not executable flow declarations`() {
        val symbols = producers.all.filter { it.kind.category in setOf(SymbolCategory.SCHEMA, SymbolCategory.RESOURCE) }
        val map = fixture.map(producers.all)

        symbols.forEach { symbol ->
            assertEquals(
                listOf("affects"),
                checkNotNull(map.explorerSelection(fixture.fileId, symbol.id.value)).tabs.map { it.id },
            )
        }
    }

    @Test
    fun `producer types offer flow while their functions and properties also offer sequence`() {
        val symbols = (producers.kotlin + producers.java + producers.resources).filter {
            it.kind.category == SymbolCategory.TYPE || it.kind.category == SymbolCategory.CALLABLE ||
                it.kind.id in setOf("kotlin.property", "java.field")
        }
        val map = fixture.map(producers.all)

        symbols.forEach { symbol ->
            val expected = when {
                symbol.kind.id in setOf("kotlin.constructor", "java.constructor") -> listOf("affects")
                symbol.kind.category == SymbolCategory.TYPE -> listOf("flow", "affects")
                else -> listOf("flow", "sequence", "affects")
            }
            val node = if (symbol.declaration == null) "m:repo//:app" else fixture.fileId
            assertEquals(
                expected,
                checkNotNull(map.explorerSelection(node, symbol.id.value)).tabs.map { it.id },
                symbol.kind.id,
            )
        }
    }
}
