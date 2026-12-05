package io.github.krosstack.kscope.benchmark.gold

import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals

class PriorityLabelAddressProbeTest {
    @Test
    fun `priority resource consumers name the ordinary function declaration`() {
        val gold = GoldLoader.load(Path.of(checkNotNull(System.getProperty("kscope.gold"))))
        val ids = (1..4).map { "compose_resource_to_consumer:00$it" }
        val consumers = gold.relationships.relationships.filter { it.id in ids }.map { it.to }

        assertEquals(4, consumers.size)
        assertEquals(List(4) { "function" }, consumers.map { it.kind })
        assertEquals(List(4) { 49 }, consumers.map { it.line })
        assertEquals(List(4) { "sample.tasktide.ui.shared.priorityLabel" }, consumers.map { it.fqName })
        assertEquals(listOf(listOf(52), listOf(50), listOf(51), listOf(53)), consumers.map { it.lines })
    }
}
