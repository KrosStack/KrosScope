package io.github.krosstack.kscope.benchmark.agent

import java.time.Duration

internal data class RunnerSettings(
    val arms: List<Arm>,
    val repeats: Int,
    val seed: Long,
    val perRunTimeout: Duration,
    val globalCap: Duration?,
    val keepFailed: Boolean,
)
