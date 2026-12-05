package io.github.krosstack.kscope.diagram.flow.name

import io.github.krosstack.kscope.model.SymbolDescriptor
import io.github.krosstack.kscope.model.SymbolOrigin
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

internal class ReceiverDeclarationNameTest {
    private val symbols = NameSymbols()

    @Test
    fun `Compose resource accessors display the Res receiver stored in their identity`() {
        val symbol = symbols.symbol(
            SymbolDescriptor().namespace("sample").extensionProperty("priority_low", "string"),
            kind = "kotlin.property",
            origin = SymbolOrigin.Generated("compose.res", null),
        ).copy(signature = null)
        val name = declarationName(symbol)
        assertEquals("Res.string", name.receiver)
        assertEquals("Res.string.priority_low", name.displayName)
        assertNull(name.parameterTypes)
    }

    @Test
    fun `Kotlin extension receivers are separate from ordinary parameter types`() {
        val symbol = symbols.symbol(SymbolDescriptor().namespace("sample").method("read", "this:List,Int"))
        val name = declarationName(symbol)
        assertEquals("List", name.receiver)
        assertEquals("List.read", name.displayName)
        assertEquals(listOf("Int"), name.parameterTypes)
    }

    @Test
    fun `different receivers do not cause overload suffixes`() {
        val name = declarationName(symbols.symbol(SymbolDescriptor().method("read", "this:List,Int")))
        assertEquals(listOf("", ""), parameterSuffixes(listOf(name, name.copy(receiver = "Set"))))
    }
}
