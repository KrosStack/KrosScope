package io.github.krosstack.kscope.benchmark.agent.workspace

import io.github.krosstack.kscope.benchmark.agent.AgentTask

internal object WorkspaceLayout {
    const val WORKSPACE = "workspace"
    const val INDEX = "index"
    val FORBIDDEN_NAMES = setOf(
        "CLAUDE.md",
        "AGENTS.md",
        "GEMINI.md",
        ".claude",
        ".codex",
        ".cursor",
        ".kscope",
        "planning",
        "reports",
        AgentTask.PATCH,
    )
}
