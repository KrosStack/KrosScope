package io.github.krosstack.kscope.analyzer.android.viewbinding

import kotlin.test.Test
import kotlin.test.assertEquals

internal class ViewBindingInterfaceTest : ViewBindingTestBase() {
    @Test
    fun `a binding class implements the view binding interface`() {
        val declaration = run().source("ActivityMainBinding").text.lineSequence().first { "class" in it }
        val expected = "public final class ActivityMainBinding implements androidx.viewbinding.ViewBinding {"
        assertEquals(expected, declaration)
    }
}
