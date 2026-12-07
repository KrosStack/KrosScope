package io.github.krosstack.kscope.service.semantic.recovery

/** Owner-thread state shared across service reopenings for one server workspace; an ML scan resets it. */
public class SemanticRecovery(private val clock: () -> Long = System::currentTimeMillis) {
    private var failures = 0
    private var retryAt: Long? = 0
    internal var reason: String? = null
        private set
    internal var notice: String? = null
        private set

    internal fun mayStart(now: Long): Boolean = retryAt?.let { now >= it } ?: false

    internal fun now(): Long = clock()

    internal fun failed(reason: String, startup: Boolean, now: Long) {
        failures++
        this.reason = reason
        val delay = BASE_DELAY_MILLIS * (1L shl (failures - 1).coerceAtMost(MAX_FAILURES))
        retryAt = if (startup || failures >= MAX_FAILURES) null else now + delay
        val recovery = when {
            startup -> "Startup failed; no restart until a scan with ML on or a server restart."

            retryAt == null ->
                "Semantic worker retry limit reached; no restart until a scan with ML on or a server restart."

            else -> "Retry in ${delay / 60_000} minutes."
        }
        notice = "Semantic worker unavailable: $reason. $recovery The previous semantic index stays in use."
    }

    internal fun reset() {
        failures = 0
        recovered()
    }

    internal fun recovered() {
        retryAt = 0
        reason = null
        notice = null
    }

    private companion object {
        const val BASE_DELAY_MILLIS = 5 * 60_000L
        const val MAX_FAILURES = 3
    }
}
