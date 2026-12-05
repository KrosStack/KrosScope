package io.github.krosstack.kscope.service.semantic.recovery

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SemanticRecoveryTest {
    @Test
    fun `startup exit remains blocked regardless of elapsed time until an ML scan resets it`() {
        val recovery = SemanticRecovery()
        recovery.failed("worker exited before ready: runtime 14.39", true, 0)
        assertFalse(recovery.mayStart(Long.MAX_VALUE))
        assertTrue(recovery.notice.orEmpty().contains("14.39"))
        assertTrue(recovery.notice.orEmpty().contains("scan with ML"))
        recovery.reset()
        assertTrue(recovery.mayStart(0))
    }

    @Test
    fun `warm failures back off exponentially and stop at three failures`() {
        val recovery = SemanticRecovery()
        recovery.failed("inference exited", false, 0)
        assertFalse(recovery.mayStart(299_999))
        assertTrue(recovery.mayStart(300_000))
        recovery.failed("inference exited again", false, 300_000)
        assertFalse(recovery.mayStart(899_999))
        assertTrue(recovery.mayStart(900_000))
        recovery.failed("third inference exit", false, 900_000)
        assertFalse(recovery.mayStart(Long.MAX_VALUE))
        assertTrue(recovery.notice.orEmpty().contains("retry limit"))
    }

    @Test
    fun `restart starts with no failure and reset removes the diagnostic`() {
        val recovery = SemanticRecovery()
        recovery.failed("native crash", true, 0)
        assertTrue(SemanticRecovery().mayStart(0))
        recovery.reset()
        assertEquals(null, recovery.notice)
        assertNull(recovery.reason)
    }
}
