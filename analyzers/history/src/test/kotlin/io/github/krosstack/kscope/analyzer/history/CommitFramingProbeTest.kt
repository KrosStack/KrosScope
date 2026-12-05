package io.github.krosstack.kscope.analyzer.history

import kotlin.test.Test
import kotlin.test.assertEquals

class CommitFramingProbeTest {
    private val firstHash = "a".repeat(40)
    private val secondHash = "b".repeat(40)

    @Test
    fun `record separators inside raw file names do not create commits`() {
        val path = "src/a\u001eb.kt"
        val output = record(firstHash, "a@example.invalid", path) + record(secondHash, "b@example.invalid", path)

        val commits = CommitLog.parse(output)

        assertEquals(2, commits.size)
        assertEquals(listOf("a@example.invalid", "b@example.invalid"), commits.map { it.author })
        assertEquals(listOf(listOf(path), listOf(path)), commits.map { it.files })
    }

    @Test
    fun `a file name may begin with a complete commit header marker`() {
        val path = "\u001e$firstHash\u001ffake@example.invalid.kt"
        val output = record(firstHash, "a@example.invalid", "Core.kt", path)

        val commits = CommitLog.parse(output)

        assertEquals(listOf("a@example.invalid"), commits.map { it.author })
        assertEquals(listOf(listOf("Core.kt", path)), commits.map { it.files })
    }

    private fun record(hash: String, author: String, vararg files: String): String {
        val format = CommitLog.argumentsFor("captured").single { it.startsWith("--format=") }.removePrefix("--format=")
        val header = format.replace("%H", hash).replace("%ae", author)
            .replace("%x00", "\u0000").replace("%x1e", "\u001e").replace("%x1f", "\u001f")
        return header + "\u0000\n" + files.joinToString("\u0000", postfix = "\u0000")
    }
}
