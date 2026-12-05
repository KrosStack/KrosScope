package io.github.krosstack.kscope.diagram.layers

import com.sun.management.ThreadMXBean
import org.junit.jupiter.api.Assumptions.assumeTrue
import java.lang.management.ManagementFactory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

internal class SparseLayersAllocationTest {
    @Test
    fun `isolated nodes do not allocate full reachability matrices`() {
        val nodes = List(16_384) { LayerNode(it.toString(), it.toString()) }
        val allocations = ManagementFactory.getThreadMXBean() as? ThreadMXBean
        assumeTrue(allocations?.isThreadAllocatedMemorySupported == true, "Thread allocation monitoring is unavailable")
        val counter = checkNotNull(allocations)
        val wasEnabled = counter.isThreadAllocatedMemoryEnabled
        counter.isThreadAllocatedMemoryEnabled = true
        try {
            val thread = Thread.currentThread().id
            val before = counter.getThreadAllocatedBytes(thread)

            val result = Layers.of(nodes, emptyList())

            val allocated = counter.getThreadAllocatedBytes(thread) - before
            assertEquals(nodes.size, result.parts.size)
            assertEquals(setOf(0), nodes.map { result.layerOf(it.key) }.toSet())
            assertEquals(emptySet(), result.shortcuts)
            assertEquals(emptySet(), result.back)
            assertTrue(allocated in 1..(nodes.size * 3072L), "Layering allocated $allocated bytes")
        } finally {
            counter.isThreadAllocatedMemoryEnabled = wasEnabled
        }
    }
}
