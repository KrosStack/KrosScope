package io.github.krosstack.kscope.benchmark.agent.launch.lifecycle

import io.github.krosstack.kscope.benchmark.agent.launch.ProcessPhase
import java.io.ByteArrayInputStream
import java.io.IOException
import java.io.InputStream
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class StreamCaptureTest {
    @Test
    fun `invalid UTF8 is reported as a collection failure`() {
        val capture = StreamCapture(ByteArrayInputStream(byteArrayOf(0xc3.toByte())))

        capture.finish()

        assertEquals(ProcessPhase.COLLECT_OUTPUT, capture.failures().single().phase)
    }

    @Test
    fun `failed collection retains received bytes and closes its stream`() {
        var index = 0
        var closed = false
        val stream = object : InputStream() {
            override fun read(): Int {
                if (index == 3) throw IOException("read failed")
                return "abc"[index++].code
            }

            override fun close() {
                closed = true
            }
        }
        val capture = StreamCapture(stream)

        val output = capture.finish()

        assertEquals("abc", output)
        assertEquals(ProcessPhase.COLLECT_OUTPUT, capture.failures().single().phase)
        assertTrue(closed)
    }
}
