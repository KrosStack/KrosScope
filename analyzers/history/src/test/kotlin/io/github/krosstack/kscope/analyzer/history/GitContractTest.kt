package io.github.krosstack.kscope.analyzer.history

import java.nio.file.Files
import java.time.Duration
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs

class GitContractTest {
    @Test
    fun `the history producer invalidates stored output after revision and path parsing changes`() {
        val producer = GitHistoryProducer().descriptor.producer

        assertEquals("kscope.history.git" to "3", producer.id to producer.version)
    }

    @Test
    fun `file names that git would quote are read as they are`() {
        val output = "\u0000\u001Eabc\u001Fa@example.invalid\u0000\n" +
            "dir/a\tb.kt\u0000dir/say \"hi\".kt\u0000back\\slash.kt\u0000" +
            "\u0000\u001Edef\u001Fb@example.invalid\u0000\nPlain.kt\u0000"

        val commits = CommitLog.parse(output)

        assertEquals(listOf("dir/a\tb.kt", "dir/say \"hi\".kt", "back\\slash.kt"), commits.first().files)
        assertEquals(listOf("Plain.kt"), commits.last().files)
        assertEquals("b@example.invalid", commits.last().author)
    }

    @Test
    fun `history is read from the revision the scan captured`() = SyntheticRepository().use { repository ->
        repository.commit("alice", "Core.kt" to "1")
        repository.commit("alice", "Core.kt" to "2")
        val captured = repository.head()
        repository.commit("alice", "Core.kt" to "3")

        val emitted = produceHistory(repository.files(), repository.directory, captured)

        assertEquals(2.0, emitted.metricOf("Core.kt", COMMITS))
    }

    @Test
    fun `a git that cannot start is reported without the checkout path`() {
        val directory = Files.createTempDirectory("kscope-no-start")
        try {
            val result = GitProcess("git-that-does-not-exist-kscope", Duration.ofSeconds(5))
                .run(directory, listOf("log"))

            assertIs<GitResult.Incomplete>(result)
            assertFalse(directory.toString() in result.reason, result.reason)
        } finally {
            directory.toFile().deleteRecursively()
        }
    }
}
