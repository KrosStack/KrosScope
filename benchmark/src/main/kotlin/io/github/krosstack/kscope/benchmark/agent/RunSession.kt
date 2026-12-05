package io.github.krosstack.kscope.benchmark.agent

import io.github.krosstack.kscope.benchmark.agent.launch.AgentRequest
import io.github.krosstack.kscope.benchmark.agent.workspace.PreparedContext
import io.github.krosstack.kscope.benchmark.agent.workspace.Workspace
import java.nio.file.Path

internal data class RunSession(
    val task: AgentTask,
    val arm: Arm,
    val repeat: Int,
    val workspace: Workspace,
    val logs: Path,
    val context: PreparedContext,
    val request: AgentRequest,
    val start: RunStart,
    val inputs: String,
)
