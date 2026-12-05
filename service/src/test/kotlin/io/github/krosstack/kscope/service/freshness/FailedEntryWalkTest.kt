package io.github.krosstack.kscope.service.freshness

import java.io.IOException
import java.nio.file.FileVisitResult
import java.nio.file.Path
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals

class FailedEntryWalkTest {
    private val root = Path.of("checkout")

    @Test
    fun `failed entries stop at the shared deadline`() {
        var nanos = 0L
        val deadline = Deadline(1) { nanos }
        val counter = ChangedFileCounter(root, Instant.EPOCH, deadline, 10)
        assertEquals(FileVisitResult.CONTINUE, counter.visitFileFailed(root.resolve("first"), IOException("denied")))
        nanos = 2_000_000L

        assertEquals(FileVisitResult.TERMINATE, counter.visitFileFailed(root.resolve("next"), IOException("denied")))
        assertEquals(true, counter.late)
        assertEquals(true, counter.unreadable)
        assertEquals(0, counter.changed)
    }

    @Test
    fun `failed entries count towards the file bound`() {
        val counter = ChangedFileCounter(root, Instant.EPOCH, Deadline(1) { 0L }, 1)
        assertEquals(FileVisitResult.CONTINUE, counter.visitFileFailed(root.resolve("first"), IOException("denied")))

        assertEquals(FileVisitResult.TERMINATE, counter.visitFileFailed(root.resolve("next"), IOException("denied")))
        assertEquals(true, counter.tooMany)
        assertEquals(false, counter.late)
        assertEquals(0, counter.changed)
    }

    @Test
    fun `failed entries cooperate with worker interruption`() {
        val counter = ChangedFileCounter(root, Instant.EPOCH, Deadline(1) { 0L }, 10)
        Thread.currentThread().interrupt()
        try {
            val result = counter.visitFileFailed(root.resolve("next"), IOException("denied"))

            assertEquals(FileVisitResult.TERMINATE, result)
            assertEquals(true, counter.late)
            assertEquals(true, Thread.currentThread().isInterrupted)
        } finally {
            Thread.interrupted()
        }
    }
}
