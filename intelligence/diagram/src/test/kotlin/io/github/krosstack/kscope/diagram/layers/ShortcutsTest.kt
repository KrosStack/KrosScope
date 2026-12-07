package io.github.krosstack.kscope.diagram.layers

import org.junit.jupiter.api.Test
import kotlin.test.assertEquals

internal class ShortcutsTest {
    @Test
    fun `shortcut rule removes a direct edge covered by a longer path`() {
        val result = LayerFixture("a>b", "b>c", "a>c").build()
        assertEquals(setOf(LayerEdge("a", "c")), result.shortcuts)
    }

    @Test
    fun `shortcut rule keeps every edge of a diamond`() {
        val result = LayerFixture("a>b", "a>c", "b>d", "c>d").build()
        assertEquals(emptySet(), result.shortcuts)
    }

    @Test
    fun `shortcut rule recognizes a path through two other parts`() {
        val result = LayerFixture("a>b", "b>c", "c>d", "a>d").build()
        assertEquals(setOf(LayerEdge("a", "d")), result.shortcuts)
    }

    @Test
    fun `shortcut rule keeps internal edges even with another internal path`() {
        val result = LayerFixture("a>b", "b>c", "c>a", "a>c").build()
        assertEquals(emptySet(), result.shortcuts)
    }

    @Test
    fun `shortcut rule keeps parallel edges from a circle without another part`() {
        val result = LayerFixture("a>b", "b>a", "a>c", "b>c").build()
        assertEquals(emptySet(), result.shortcuts)
    }

    @Test
    fun `shortcut rule gives every edge between two parts the same answer`() {
        val result = LayerFixture("a>b", "b>a", "a>c", "b>c", "a>d", "d>c").build()
        assertEquals(setOf(LayerEdge("a", "c"), LayerEdge("b", "c")), result.shortcuts)
    }
}
