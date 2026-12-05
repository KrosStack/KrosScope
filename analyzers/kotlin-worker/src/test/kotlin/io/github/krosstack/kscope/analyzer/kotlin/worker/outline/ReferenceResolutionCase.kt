package io.github.krosstack.kscope.analyzer.kotlin.worker.outline

internal data class ReferenceResolutionCase(
    val name: String,
    val sources: Map<String, String>,
    val inlined: Boolean = true,
    val notInlined: List<String> = emptyList(),
    val pluginId: String = "java",
    val callName: String = "setup",
    val hasLambda: Boolean = false,
)
