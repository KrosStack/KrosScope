package io.github.krosstack.kscope.service.semantic.recovery

import java.io.IOException
import java.nio.file.Path

internal class SemanticRecoveryNotice(private val directory: Path, private val recovery: SemanticRecovery) {
    private var persistenceProblem: String? = null

    fun save(started: Boolean) {
        if (recovery.notice != null || started) persist(recovery.notice)
    }

    fun reset() {
        recovery.reset()
        persist(null)
    }

    fun notice(fallback: String?): String? = listOfNotNull(recovery.notice ?: fallback, persistenceProblem)
        .joinToString(" ").takeIf { it.isNotBlank() }

    private fun persist(notice: String?) {
        persistenceProblem = try {
            SemanticFailureFile.write(directory, notice)
            null
        } catch (failure: IOException) {
            "Semantic worker status could not be saved: ${failure.message}"
        }
    }
}
