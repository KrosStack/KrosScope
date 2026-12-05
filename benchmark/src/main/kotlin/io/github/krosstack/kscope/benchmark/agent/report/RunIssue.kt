package io.github.krosstack.kscope.benchmark.agent.report

import io.github.krosstack.kscope.benchmark.agent.Arm
import kotlinx.serialization.Serializable

@Serializable
internal data class RunIssue(val taskId: String, val arm: Arm, val repeat: Int, val reason: String)
