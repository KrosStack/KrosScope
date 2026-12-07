package io.github.krosstack.kscope.benchmark.agent.launch

import java.io.Closeable
import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class LiveProcessesTest {
    @Test
    fun `shutdown attempts every cleanup when another cleanup fails`() {
        val closed = mutableSetOf<String>()
        LiveProcesses.acquire { Closeable { closed += "first" } }
        LiveProcesses.acquire {
            Closeable {
                closed += "second"
                throw IOException("cleanup failed")
            }
        }

        LiveProcesses.closeAll()

        assertEquals(setOf("first", "second"), closed)
    }

    @Test
    fun `unexpected cleanup failure still releases the remaining registrations`() {
        val closed = mutableSetOf<String>()
        LiveProcesses.acquire { Closeable { closed += "first" } }
        LiveProcesses.acquire {
            Closeable {
                closed += "second"
                error("unexpected cleanup failure")
            }
        }

        assertFailsWith<IllegalStateException> { LiveProcesses.closeAll() }

        assertEquals(setOf("first", "second"), closed)
        closed.clear()
        LiveProcesses.closeAll()
        assertEquals(emptySet(), closed)
    }
}
