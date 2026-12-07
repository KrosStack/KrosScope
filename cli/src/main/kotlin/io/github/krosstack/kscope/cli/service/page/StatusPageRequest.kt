package io.github.krosstack.kscope.cli.service.page

import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.net.Socket

internal data class StatusPageRequest(val method: String, val target: String, val host: String?) {
    companion object {
        const val MAX_HEAD_BYTES = 32_768

        fun read(client: Socket): StatusPageRequest? = read(RequestHeadInput(client))

        fun read(input: InputStream): StatusPageRequest? = readHead(input)?.let(::parse)

        private fun parse(head: String): StatusPageRequest? {
            val lines = head.split("\r\n")
            val parts = lines.first().split(' ')
            val host = lines.drop(1).firstNotNullOfOrNull(::hostOf)
            return if (parts.size == REQUEST_LINE_PARTS) StatusPageRequest(parts[0], parts[1], host) else null
        }

        private fun hostOf(line: String): String? {
            val name = line.substringBefore(':', "")
            return if (name.equals("host", ignoreCase = true)) line.substringAfter(':').trim() else null
        }

        private fun readHead(input: InputStream): String? {
            val bytes = ByteArrayOutputStream()
            var tail = 0
            while (bytes.size() < MAX_HEAD_BYTES) {
                val next = input.read()
                if (next < 0) return null
                bytes.write(next)
                tail = (tail shl Byte.SIZE_BITS) or next
                if (tail == HEAD_END_BYTES) return bytes.toString(Charsets.ISO_8859_1).removeSuffix(HEAD_END)
            }
            throw IOException("Request head exceeds the limit")
        }

        private const val REQUEST_LINE_PARTS = 3
        private const val HEAD_END = "\r\n\r\n"
        private const val HEAD_END_BYTES = 0x0D0A0D0A
    }
}
