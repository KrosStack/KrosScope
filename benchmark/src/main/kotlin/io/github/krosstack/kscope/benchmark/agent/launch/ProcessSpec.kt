package io.github.krosstack.kscope.benchmark.agent.launch

import java.nio.file.Path

internal class ProcessSpec(
    command: List<String>,
    val directory: Path,
    val environment: Map<String, String>,
    val stdin: Path?,
    val stderr: Path?,
) {
    val command: List<String> by lazy { ExecutableLocator.command(command) }
}
