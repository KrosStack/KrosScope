package io.github.krosstack.kscope.diagram.flow

import io.github.krosstack.kscope.diagram.flow.name.ProducerNameSymbols
import io.github.krosstack.kscope.diagram.flow.walk.FlowWorld
import io.github.krosstack.kscope.model.SymbolCategory
import io.github.krosstack.kscope.model.SymbolKind
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

internal class FlowKindTest {
    @Test
    fun `only native library build kinds offer declaration flows`() {
        val world = FlowContractWorld()
        for (kind in listOf("cmake.library", "cargo.library", "ndk.library")) {
            val symbol = world.fixture.world.symbols.getValue(world.library(kind))
            assertEquals(FlowKind.DECLARATION, flowKind(symbol), kind)
            for (other in listOf("cmake.executable", "cargo.binary", "ndk.module", "npm.package")) {
                assertNull(flowKind(symbol.copy(kind = SymbolKind(other, SymbolCategory.BUILD))), other)
            }
        }
    }

    @Test
    fun `types offer type flows`() {
        val world = FlowWorld()
        for (kind in listOf("kotlin.class", "kotlin.interface", "kotlin.object", "java.class", "java.interface")) {
            val id = world.type("Example", kind = kind)
            assertEquals(FlowKind.TYPE, flowKind(world.world.symbols.getValue(id)), kind)
        }
    }

    @Test
    fun `functions and methods offer declaration flows`() {
        val symbols = ProducerNameSymbols()
        for (kind in listOf("kotlin.function", "java.method")) {
            val symbol = symbols.symbol("kscope gradle alpha//:app main example/Example#read().", "read", kind)
            assertEquals(FlowKind.DECLARATION, flowKind(symbol), kind)
        }
    }

    @Test
    fun `properties and fields offer declaration flows`() {
        val world = FlowWorld()
        val id = world.world.property("value", world.type("Example"))
        val property = world.world.symbols.getValue(id)
        assertEquals(FlowKind.DECLARATION, flowKind(property))
        assertEquals(
            FlowKind.DECLARATION,
            flowKind(property.copy(kind = SymbolKind("java.field", SymbolCategory.VARIABLE))),
        )
    }

    @Test
    fun `native JNI route and operation contracts offer declaration flows`() {
        val world = FlowContractWorld()
        for (id in listOf(world.native, world.contract, world.route, world.operation)) {
            val symbol = world.fixture.world.symbols.getValue(id)
            assertEquals(FlowKind.DECLARATION, flowKind(symbol), symbol.kind.id)
        }
    }

    @Test
    fun `contract support follows the category rather than a list of known producers`() {
        val world = FlowContractWorld()
        val symbol = world.fixture.world.symbols.getValue(world.contract)
        assertEquals(
            FlowKind.DECLARATION,
            flowKind(symbol.copy(kind = SymbolKind("example.contract", SymbolCategory.CONTRACT))),
        )
    }

    @Test
    fun `constructors and parameters offer no flow`() {
        val symbols = ProducerNameSymbols()
        val constructor = symbols.symbol(
            "kscope gradle alpha//:app main example/Example#`<init>`().",
            "<init>",
            "kotlin.function",
        )
        for (kind in listOf("kotlin.constructor", "java.constructor", "kotlin.initializer", "java.initializer")) {
            assertNull(flowKind(constructor.copy(kind = SymbolKind(kind, SymbolCategory.CALLABLE))), kind)
        }
        val parameter = symbols.symbol(
            "kscope gradle alpha//:app main example/Example#read().(value)",
            "value",
            "kotlin.parameter",
        )
        for (kind in listOf("kotlin.parameter", "java.parameter", "kotlin.local-variable")) {
            assertNull(flowKind(parameter.copy(kind = SymbolKind(kind, SymbolCategory.VARIABLE))), kind)
        }
    }

    @Test
    fun `packages resources components schemas and build symbols offer no flow`() {
        val world = FlowWorld()
        val symbol = world.world.symbols.getValue(world.function("read"))
        val kinds = listOf(
            SymbolKind("typescript.file", SymbolCategory.PACKAGE),
            SymbolKind("android.resource.string", SymbolCategory.RESOURCE),
            SymbolKind("android.manifest.activity", SymbolCategory.COMPONENT),
            SymbolKind("openapi.document", SymbolCategory.SCHEMA),
            SymbolKind("npm.package", SymbolCategory.BUILD),
        )
        for (kind in kinds) {
            assertNull(flowKind(symbol.copy(kind = kind)), kind.id)
        }
        assertNull(flowKind(symbol.copy(kind = SymbolKind("openapi.operation", SymbolCategory.SCHEMA))))
    }
}
