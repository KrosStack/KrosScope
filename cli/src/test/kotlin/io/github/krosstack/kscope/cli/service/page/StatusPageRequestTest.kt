package io.github.krosstack.kscope.cli.service.page

import com.sun.management.ThreadMXBean
import java.io.IOException
import java.lang.management.ManagementFactory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

class StatusPageRequestTest {
    @Test
    fun `a newly accepted 32 KiB head is read without quadratic allocation`() {
        val allocations = ManagementFactory.getPlatformMXBean(ThreadMXBean::class.java)
        assertTrue(allocations.isThreadAllocatedMemorySupported)
        assertTrue(allocations.isThreadAllocatedMemoryEnabled)
        val expected = StatusPageRequest("GET", "/tok/", "127.0.0.1:4000")
        val small = "GET /tok/ HTTP/1.1\r\nHost: 127.0.0.1:4000\r\n\r\n"
        repeat(20) {
            assertEquals(expected, StatusPageRequest.read(small.byteInputStream(Charsets.ISO_8859_1)))
        }
        val prefix = "GET /tok/ HTTP/1.1\r\nHost: 127.0.0.1:4000\r\nX-Padding: "
        val head = prefix + "a".repeat(32_768 - prefix.length - 4) + "\r\n\r\n"
        val input = head.byteInputStream(Charsets.ISO_8859_1)
        assertEquals(32_768, input.available())
        val thread = Thread.currentThread().id
        val before = allocations.getThreadAllocatedBytes(thread)

        val request = StatusPageRequest.read(input)

        val allocated = allocations.getThreadAllocatedBytes(thread) - before
        assertEquals(expected, request)
        assertEquals(0, input.available())
        assertTrue(allocated in 0L..4_194_304L, "Allocated $allocated bytes for a 32768 byte head")
    }

    @Test
    fun `overlapping partial terminators do not consume the body`() {
        val head = "GET /tok/ HTTP/1.1\r\nHost: 127.0.0.1:4000\r\nX-Padding: \r\r\n\rX\r\n\r\n"
        val input = (head + "body").byteInputStream(Charsets.ISO_8859_1)

        val request = StatusPageRequest.read(input)

        assertEquals(StatusPageRequest("GET", "/tok/", "127.0.0.1:4000"), request)
        assertEquals("body", input.readAllBytes().toString(Charsets.ISO_8859_1))
    }

    @Test
    fun `a terminator one byte beyond the limit is refused`() {
        val prefix = "GET /tok/ HTTP/1.1\r\nHost: 127.0.0.1:4000\r\nX-Padding: "
        val head = prefix + "a".repeat(32_769 - prefix.length - 4) + "\r\n\r\n"
        val input = head.byteInputStream(Charsets.ISO_8859_1)

        val failure = assertFailsWith<IOException> { StatusPageRequest.read(input) }

        assertEquals("Request head exceeds the limit", failure.message)
        assertEquals(1, input.available())
    }

    @Test
    fun `an unfinished terminator at the end of input is unreadable`() {
        val input = "GET /tok/ HTTP/1.1\r\nHost: 127.0.0.1:4000\r\n\r".byteInputStream()

        val request = StatusPageRequest.read(input)

        assertNull(request)
        assertEquals(0, input.available())
    }
}
