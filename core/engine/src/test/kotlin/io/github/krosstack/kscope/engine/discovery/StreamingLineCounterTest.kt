package io.github.krosstack.kscope.engine.discovery

import kotlin.test.Test
import kotlin.test.assertEquals

class StreamingLineCounterTest {
    @Test
    fun `plain text counts complete and unterminated lines across reads`() {
        assertCount(2, "one\ntwo\n".toByteArray())
        assertCount(2, "one\ntwo".toByteArray())
        assertCount(2, "one\r\ntwo\r\n".toByteArray())
        assertCount(1, "\n".toByteArray())
        assertCount(1, "tail".toByteArray())
        assertCount(0, byteArrayOf())
    }

    @Test
    fun `a NUL anywhere makes unmarked text binary`() {
        val text = "line\n".repeat(20_000).toByteArray()
        assertCount(0, text + byteArrayOf(0) + text)
        assertCount(0, byteArrayOf(0x89.toByte(), 0x50, 0x4e, 0x47, 13, 10, 26, 10, 0))
        assertCount(0, byteArrayOf(0))
        assertCount(0, "one\ntwo".toByteArray(Charsets.UTF_16LE))
        assertCount(0, "one\ntwo".toByteArray(Charsets.UTF_16BE))
    }

    @Test
    fun `UTF-8 mark counts as ordinary text`() {
        val mark = byteArrayOf(0xef.toByte(), 0xbb.toByte(), 0xbf.toByte())
        assertCount(2, mark + "one\ntwo".toByteArray())
        assertCount(1, mark)
        assertCount(0, mark + byteArrayOf(0))
    }

    @Test
    fun `marked UTF-16 counts newline code units in both byte orders`() {
        assertEncoded("UTF-16LE", byteArrayOf(0xff.toByte(), 0xfe.toByte()))
        assertEncoded("UTF-16BE", byteArrayOf(0xfe.toByte(), 0xff.toByte()))
    }

    @Test
    fun `marked UTF-32 takes precedence over UTF-16 and counts code units in both byte orders`() {
        assertEncoded("UTF-32LE", byteArrayOf(0xff.toByte(), 0xfe.toByte(), 0, 0))
        assertEncoded("UTF-32BE", byteArrayOf(0, 0, 0xfe.toByte(), 0xff.toByte()))
    }

    private fun assertEncoded(charsetName: String, mark: ByteArray) {
        val encoding = charset(charsetName)
        assertCount(0, mark)
        assertCount(1, mark + "\n".toByteArray(encoding))
        assertCount(2, mark + "one\r\ntwo\n".toByteArray(encoding))
        assertCount(2, mark + "\u010a\u0a00\u0000\nlast\u010a\u0a00".toByteArray(encoding))
        assertCount(1, mark + "a\u0000".toByteArray(encoding))
        assertCount(1, mark + "\ud83d\ude00".toByteArray(encoding))
        assertCount(20_001, mark + ("line\n".repeat(20_000) + "\u010a\u0a00").toByteArray(encoding))
    }

    private fun assertCount(expected: Int, bytes: ByteArray) {
        for (pieceSize in listOf(1, 2, 3, 64 * 1024)) {
            val counter = StreamingLineCounter()
            counter.accept(byteArrayOf(0, 10), length = 0)
            var offset = 0
            while (offset < bytes.size) {
                val length = minOf(pieceSize, bytes.size - offset)
                val buffer = ByteArray(length + 4) { 0 }
                bytes.copyInto(buffer, endIndex = offset + length, startIndex = offset)
                counter.accept(buffer, length)
                offset += length
            }
            assertEquals(expected, counter.count(), "piece size $pieceSize, ${bytes.size} bytes")
            assertEquals(expected, counter.count(), "count is stable")
        }
    }
}
