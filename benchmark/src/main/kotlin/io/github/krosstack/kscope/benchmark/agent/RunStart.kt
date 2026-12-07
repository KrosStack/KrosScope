package io.github.krosstack.kscope.benchmark.agent

import java.nio.file.Path
import java.time.Instant

internal class RunStart(
    val root: Path,
    val deadline: RunDeadline,
    val instant: Instant = Instant.now(),
    val clock: Long = System.nanoTime(),
)
