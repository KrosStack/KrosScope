package io.github.krosstack.kscope.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

class MethodCommaIdentityProbeTest {
    @Test
    fun `one comma named parameter type differs from two parameter types`() {
        val single = MethodDisambiguator.render(null, listOf(DeclaredParameterType("A,B")))
        val pair = MethodDisambiguator.render(null, listOf(DeclaredParameterType("A"), DeclaredParameterType("B")))
        val module = ModuleId("repo//:app")
        val singleIdentity = SymbolIdentity.workspace(module, "main", SymbolDescriptor().method("take", single))
        val singleId = singleIdentity.toSymbolId()
        val pairId = SymbolIdentity.workspace(module, "main", SymbolDescriptor().method("take", pair)).toSymbolId()

        assertNotEquals(singleId, pairId)
        assertEquals("A%2CB", single)
        assertEquals("A,B", pair)
        assertEquals(ParsedSymbolId.Valid(singleIdentity), SymbolId.parse(singleId.value))
        assertEquals("A%252CB", MethodDisambiguator.render(null, listOf(DeclaredParameterType("A%2CB"))))
        val receiverAndVararg = MethodDisambiguator.render("A,B", listOf(DeclaredParameterType("A,B", isVararg = true)))
        assertEquals("this:A%2CB,vararg:A%2CB", receiverAndVararg)
    }
}
