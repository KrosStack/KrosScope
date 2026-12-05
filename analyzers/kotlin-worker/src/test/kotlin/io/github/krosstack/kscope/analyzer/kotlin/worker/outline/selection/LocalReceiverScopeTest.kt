package io.github.krosstack.kscope.analyzer.kotlin.worker.outline.selection

import kotlin.test.Test

class LocalReceiverScopeTest {
    @Test
    fun `an implicit parameter of a typed lambda initializer blocks an outer alias`() {
        assertOtherReceiver("val action: (Helpers) -> Unit = { it.setup(target) }", alias = "it")
    }

    @Test
    fun `an implicit lambda parameter blocks an outer receiver alias`() {
        assertOtherReceiver("listOf(Helpers()).forEach { it.setup(target) }", alias = "it")
    }

    @Test
    fun `a destructured local blocks an outer receiver alias`() {
        assertOtherReceiver("with(target) { val (self, _) = Pair(Helpers(), 0); self.setup(target) }")
    }

    @Test
    fun `a lambda parameter blocks receiver type lookup through an outer alias`() {
        assertOtherReceiver("listOf(Helpers()).forEach { self: Helpers -> self.setup(target) }", listOf("Helpers"))
    }

    @Test
    fun `a destructured lambda parameter blocks an outer receiver alias`() {
        assertOtherReceiver("listOf(Pair(Helpers(), 0)).forEach { (self, _) -> self.setup(target) }")
    }

    @Test
    fun `a for variable blocks an outer receiver alias`() {
        assertOtherReceiver("for (self: Helpers in listOf(Helpers())) { self.setup(target) }", listOf("Helpers"))
    }

    @Test
    fun `a destructured for variable blocks an outer receiver alias`() {
        assertOtherReceiver("for ((self, _) in listOf(Pair(Helpers(), 0))) { self.setup(target) }")
    }

    @Test
    fun `a catch parameter blocks an outer receiver alias`() {
        assertOtherReceiver("try {} catch (self: Helpers) { self.setup(target) }", listOf("Helpers"))
    }

    @Test
    fun `a when subject blocks an outer receiver alias`() {
        assertOtherReceiver("when (val self = Helpers()) { else -> self.setup(target) }", listOf("Helpers"))
    }

    @Test
    fun `a nested functions parameter blocks an outer receiver alias`() {
        assertOtherReceiver("fun configure(self: Helpers) { self.setup(target) }", listOf("Helpers"))
    }
}
