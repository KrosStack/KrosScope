package io.github.krosstack.kscope.benchmark.agent.verification

import io.github.krosstack.kscope.benchmark.agent.CompileStatus
import io.github.krosstack.kscope.benchmark.agent.RunFailure
import kotlinx.serialization.Serializable

@Serializable
internal data class ValidationAttempt(
    val repeat: Int,
    val baseFails: Boolean?,
    val referencePasses: Boolean?,
    val baseSeconds: Long,
    val referenceSeconds: Long,
    val baseCompile: CompileStatus,
    val referenceMissing: List<String> = emptyList(),
    val referenceRegressions: List<String> = emptyList(),
    val baseFailure: RunFailure? = null,
    val referenceFailure: RunFailure? = null,
)

@Serializable
internal data class TaskValidationResult(
    val taskId: String,
    val valid: Boolean,
    val problems: List<String>,
    val attempts: List<ValidationAttempt>,
)
