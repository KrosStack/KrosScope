package io.github.krosstack.kscope.benchmark.agent.launch.containment

import io.github.krosstack.kscope.benchmark.agent.launch.ProcessFailure
import java.io.IOException

internal class ProcessStartException(val failures: List<ProcessFailure>) : IOException(failures.first().detail)
