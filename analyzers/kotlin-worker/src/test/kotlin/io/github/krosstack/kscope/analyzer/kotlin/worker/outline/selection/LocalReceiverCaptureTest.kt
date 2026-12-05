package io.github.krosstack.kscope.analyzer.kotlin.worker.outline.selection

import io.github.krosstack.kscope.analyzer.kotlin.worker.outline.HelperReceiver
import kotlin.test.Test

class LocalReceiverCaptureTest {
    @Test
    fun `a lambda initializer without an expected parameter declines an alias named it`() {
        assertOtherReceiver("val action = { it.setup(target) }", alias = "it")
    }

    @Test
    fun `a for variable does not shadow a receiver in the iterable expression`() {
        assertLocalReceiver(
            "for (self in listOf(self.setup(target))) {}",
            HelperReceiver.SELF,
            listOf("ConventionPlugin"),
        )
    }

    @Test
    fun `a catch parameter does not shadow a receiver in the try body`() {
        assertLocalReceiver(
            "try { self.setup(target) } catch (self: Helpers) {}",
            HelperReceiver.SELF,
            listOf("ConventionPlugin"),
        )
    }

    @Test
    fun `a when subject does not shadow a receiver in its initializer`() {
        assertLocalReceiver(
            "when (val self = self.setup(target)) { else -> Unit }",
            HelperReceiver.SELF,
            listOf("ConventionPlugin"),
        )
    }

    @Test
    fun `a receiver lambda declines a captured alias named it`() {
        assertOtherReceiver("with(target) { it.setup(target) }", alias = "it")
    }

    @Test
    fun `a nested function captures an unshadowed outer receiver alias`() {
        assertLocalReceiver("fun configure() { self.setup(target) }", HelperReceiver.SELF, listOf("ConventionPlugin"))
    }

    @Test
    fun `a local function name does not shadow a value receiver`() {
        assertLocalReceiver(
            "with(target) { fun self() { Helpers() }; self.setup(target) }",
            HelperReceiver.SELF,
            listOf("ConventionPlugin"),
        )
    }

    @Test
    fun `a local class name does not shadow a value receiver`() {
        assertLocalReceiver(
            "with(target) { class self; self.setup(target) }",
            HelperReceiver.SELF,
            listOf("ConventionPlugin"),
        )
    }

    @Test
    fun `a completed loop does not shadow the following receiver`() {
        assertLocalReceiver(
            "for (self in emptyList<Helpers>()) {}; self.setup(target)",
            HelperReceiver.SELF,
            listOf("ConventionPlugin"),
        )
    }
}
