package io.github.krosstack.kscope.benchmark.agent.launch.containment

import java.io.Closeable
import java.io.IOException

/** Containment is established before command launch; platform guarantees are specified in docs/benchmark.md. */
internal interface ProcessContainment : Closeable {
    companion object {
        fun establish(reportFailure: (IOException) -> Unit): ProcessContainment =
            if (System.getProperty("os.name").startsWith("Windows")) WindowsJob() else UnixProcessGroup(reportFailure)
    }
}
