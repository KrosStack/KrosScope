package io.github.krosstack.kscope.service.freshness

import io.github.krosstack.kscope.service.TemporaryTree
import java.nio.file.Files
import java.nio.file.Path
import java.time.Instant
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

class UnreadableFolderFreshnessTest {
    private val base: Path = Files.createTempDirectory("kscope-freshness-unreadable").toRealPath()
    private val scan: Instant = Instant.parse("2026-01-01T00:00:00Z")
    private val times = ScanTimes(1, scan.toString(), scan.toString())

    @AfterTest
    fun cleanUp() {
        TemporaryTree.deleteEventually(base)
    }

    @Test
    fun `a folder whose walk fails is not checked and says why`() {
        val checkout = Checkout(base.resolve("missing"), null, tree = true)

        val question = CheckoutQuestion(checkout, times, 300, Deadline(60_000))
        val change = question.answer(GitChanges("unused", StartedProcesses()))

        assertEquals(FreshnessState.NOT_CHECKED, change.tree)
        assertNotNull(change.doubt)
    }
}
