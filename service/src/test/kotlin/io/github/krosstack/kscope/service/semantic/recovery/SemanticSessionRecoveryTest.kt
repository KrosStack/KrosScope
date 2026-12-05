package io.github.krosstack.kscope.service.semantic.recovery

import io.github.krosstack.kscope.service.semantic.FakeSemanticComponents
import io.github.krosstack.kscope.service.semantic.WorkerEmbeddingProvider.Refusal
import io.github.krosstack.kscope.service.semantic.query.QueryDeadline
import io.github.krosstack.kscope.service.semantic.query.SemanticWorkerSession
import org.junit.jupiter.api.io.TempDir
import java.io.IOException
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class SemanticSessionRecoveryTest {
    @Test
    fun `query startup exit cannot restart through another query or idle expiry`(@TempDir root: Path) {
        val fake = FakeSemanticComponents(root)
        fake.startFailure = IOException("Native exit before handshake")
        var clock = 0L
        SemanticWorkerSession(fake::open, { clock }).use { session ->
            assertIs<SemanticWorkerSession.Reply.Refused>(session.query("first", QueryDeadline()))
            clock = 60 * 60_000L
            session.expire()
            session.invalidate()
            val reply = assertIs<SemanticWorkerSession.Reply.Unavailable>(session.query("second", QueryDeadline()))
            assertEquals(1, fake.starts)
            assertTrue(reply.problem.reason.contains("Native exit before handshake"))
        }
        assertEquals(1, fake.starts)
    }

    @Test
    fun `successful warm query restarts preserve the increasing failure count`(@TempDir root: Path) {
        val fake = FakeSemanticComponents(root)
        var clock = 0L
        SemanticWorkerSession(fake::open, { clock }).use { session ->
            listOf(0L, 300_000L, 900_000L).forEach { instant ->
                clock = instant
                fake.queryRefusal = null
                assertIs<SemanticWorkerSession.Reply.Embedded>(session.query("working", QueryDeadline()))
                fake.queryRefusal = Refusal.WORKER_FAILED
                assertIs<SemanticWorkerSession.Reply.Refused>(session.query("failed", QueryDeadline()))
                assertIs<SemanticWorkerSession.Reply.Unavailable>(session.query("too soon", QueryDeadline()))
            }
            clock = Long.MAX_VALUE
            val reply = assertIs<SemanticWorkerSession.Reply.Unavailable>(session.query("give up", QueryDeadline()))
            assertTrue(reply.problem.reason.contains("retry limit"))
        }
        assertEquals(3, fake.starts)
    }
}
