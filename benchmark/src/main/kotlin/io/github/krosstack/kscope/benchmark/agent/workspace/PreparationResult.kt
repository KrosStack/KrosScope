package io.github.krosstack.kscope.benchmark.agent.workspace

import kotlinx.serialization.Serializable

@Serializable
internal data class PreparationResult(val baseFingerprint: String, val context: PreparedContext)
