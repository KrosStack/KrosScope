package io.github.krosstack.kscope.service.semantic

import io.github.krosstack.kscope.service.semantic.WorkerEmbeddingProvider.QueryResult
import io.github.krosstack.kscope.service.semantic.WorkerEmbeddingProvider.Refusal
import io.github.krosstack.kscope.service.semantic.process.WorkerDeadlineExpired
import io.github.krosstack.kscope.service.semantic.process.WorkerOperationFailure
import io.github.krosstack.kscope.service.semantic.process.WorkerStartupFailure
import io.github.krosstack.kscope.service.semantic.query.QueryDeadline
import io.github.krosstack.kscope.spi.embedding.EmbeddingProvider
import io.github.krosstack.kscope.spi.embedding.ModelIdentity
import java.io.IOException
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock

/** Starts the worker only when needed, retaining its machine-wide reservation for the owner's lifetime. */
internal class LazyWorkerProvider(
    override val identity: ModelIdentity,
    override val id: String,
    private val start: (QueryDeadline?, ((String) -> Unit)?) -> Start,
) : EmbeddingProvider,
    AutoCloseable {
    sealed interface Start {
        class Refused(val result: QueryResult.Refused) : Start
    }

    class Started(
        val provider: EmbeddingProvider,
        val lost: () -> String?,
        val query: (String, QueryDeadline, Boolean, (String) -> Unit) -> QueryResult,
        val close: (QueryDeadline?) -> Unit,
    ) : Start

    private val lock = ReentrantLock()
    private var started: Started? = null
    private var queryOwned = false
    private var closed = false
    var startupFailure: String? = null
        private set
    val hasStarted: Boolean get() = lock.withLock { started != null }

    val lost: String? get() = lock.withLock { started?.lost?.invoke() }

    override fun cap(text: String, maxTokens: Int): String = worker { it.cap(text, maxTokens) }

    override fun embed(texts: List<String>): List<FloatArray> = worker { it.embed(texts) }

    override fun embedQuery(text: String): FloatArray = worker { it.embedQuery(text) }

    fun embedQuery(text: String, deadline: QueryDeadline, diagnostics: (String) -> Unit): QueryResult {
        if (deadline.expired()) return QueryResult.Refused(Refusal.DEADLINE_EXPIRED)
        return try {
            if (!lock.tryLock(deadline.remaining().inWholeNanoseconds, TimeUnit.NANOSECONDS)) {
                QueryResult.Refused(Refusal.WORKER_TIMED_OUT)
            } else {
                try {
                    queryLocked(text, deadline, diagnostics)
                } finally {
                    lock.unlock()
                }
            }
        } catch (failure: InterruptedException) {
            Thread.currentThread().interrupt()
            QueryResult.Refused(Refusal.WORKER_FAILED, failure.message.orEmpty())
        }
    }

    override fun close(): Unit = close(null)

    fun close(deadline: QueryDeadline?) = lock.withLock {
        closed = true
        discard(deadline)
    }

    private fun <T> worker(operation: (EmbeddingProvider) -> T): T {
        val provider = lock.withLock {
            check(!closed) { "Semantic worker is closed" }
            queryOwned = false
            when (val result = started ?: startWorker(null, null)) {
                is Started -> result.also { started = it }.provider
                is Start.Refused -> throw refusal(result, startupFailure != null)
            }
        }
        val failure: Exception = try {
            return operation(provider)
        } catch (failure: IOException) {
            failure
        } catch (failure: IllegalStateException) {
            failure
        } catch (failure: IllegalArgumentException) {
            failure
        }
        throw WorkerOperationFailure(failure)
    }

    private fun queryLocked(text: String, deadline: QueryDeadline, diagnostics: (String) -> Unit): QueryResult = when {
        deadline.expired() -> QueryResult.Refused(Refusal.DEADLINE_EXPIRED)

        closed -> QueryResult.Refused(Refusal.WORKER_FAILED, "Semantic worker is closed")

        else -> when (val running = started ?: startWorker(deadline, diagnostics)) {
            is Start.Refused -> running.result

            is Started -> {
                if (started == null) {
                    started = running
                    queryOwned = true
                }
                exchange(running, text, deadline, diagnostics)
            }
        }
    }

    private fun exchange(
        running: Started,
        text: String,
        deadline: QueryDeadline,
        diagnostics: (String) -> Unit,
    ): QueryResult {
        val result = if (deadline.expired()) {
            QueryResult.Refused(Refusal.DEADLINE_EXPIRED)
        } else {
            running.query(text, deadline, queryOwned, diagnostics)
        }
        val timely = if (result is QueryResult.Embedded && deadline.expired()) {
            QueryResult.Refused(Refusal.DEADLINE_EXPIRED)
        } else {
            result
        }
        if (timely is QueryResult.Refused && queryOwned) {
            try {
                discard(deadline)
            } catch (failure: IOException) {
                val cleanup = "cleanup failed: ${failure.message}"
                return timely.copy(detail = if (timely.detail.isEmpty()) cleanup else "${timely.detail}; $cleanup")
            }
        }
        return timely
    }

    private fun startWorker(deadline: QueryDeadline?, diagnostics: ((String) -> Unit)?): Start {
        val failure = try {
            return start(deadline, diagnostics).also { startupFailure = null }
        } catch (failure: IOException) {
            failure
        } catch (failure: IllegalArgumentException) {
            failure
        } catch (failure: IllegalStateException) {
            failure
        } catch (failure: TimeoutException) {
            failure
        }
        startupFailure = (failure as? WorkerStartupFailure)?.let { it.message.orEmpty() }
        return Start.Refused(
            QueryResult.Refused(
                when (failure) {
                    is WorkerDeadlineExpired, is TimeoutException -> Refusal.DEADLINE_EXPIRED
                    else -> Refusal.STARTUP_FAILED
                },
                failure.message.orEmpty(),
            ),
        )
    }

    private fun discard(deadline: QueryDeadline? = null) {
        val running = started
        started = null
        queryOwned = false
        running?.close?.invoke(deadline)
    }
}

private fun refusal(refused: LazyWorkerProvider.Start.Refused, latched: Boolean): IOException {
    val failure = IOException(refused.result.detail)
    val startup = refused.result.reason == Refusal.STARTUP_FAILED
    return if (startup) WorkerOperationFailure(failure, latched) else failure
}
