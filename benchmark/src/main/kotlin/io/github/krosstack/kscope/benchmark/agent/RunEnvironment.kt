package io.github.krosstack.kscope.benchmark.agent

import java.nio.file.Path

internal class RunEnvironment(
    val source: Path,
    val tempRoot: Path,
    val logs: (String) -> Path,
    val keepWorkspaces: Boolean,
)
