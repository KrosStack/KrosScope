package io.github.krosstack.kscope.benchmark.agent.workspace

import io.github.krosstack.kscope.benchmark.agent.Arm
import kotlinx.serialization.Serializable

@Serializable
internal data class PreparationInput(
    val source: String,
    val runRoot: String,
    val arm: Arm,
    val statement: String,
    val gold: Set<String>,
    val budget: Int,
    val estimator: String,
)
