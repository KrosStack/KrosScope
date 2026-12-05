package io.github.krosstack.kscope.benchmark.agent.launch.containment

import com.sun.jna.Native
import com.sun.jna.NativeLibrary
import java.io.Closeable
import java.io.IOException

internal class UnixProcessGroup(
    private val subreaper: Closeable?,
    private val reportFailure: (IOException) -> Unit,
    private val terminateGroup: () -> Unit,
) : ProcessContainment {
    constructor(reportFailure: (IOException) -> Unit) : this(
        if (System.getProperty("os.name").startsWith("Linux")) LinuxChildSubreaper() else null,
        reportFailure,
        { terminate(ProcessHandle.current().pid()) },
    ) {
        if (library.getFunction("setpgid").invokeInt(arrayOf<Any>(0, 0)) != 0) {
            throw IOException("setpgid failed with errno ${Native.getLastError()}")
        }
        Runtime.getRuntime().addShutdownHook(Thread({ close() }, "kscope-unix-cleanup"))
    }

    @Synchronized
    override fun close() {
        Closeable { terminateGroup() }.use {
            try {
                subreaper?.close()
            } catch (error: IOException) {
                reportFailure(error)
            }
        }
    }

    companion object {
        private const val SIGKILL = 9
        private const val SIGTERM = 15
        private const val ESRCH = 3
        private val library by lazy { NativeLibrary.getInstance("c") }

        fun terminate(group: Long) {
            signal(-group.toInt(), SIGKILL)
        }

        fun requestTermination(supervisor: Long) {
            signal(supervisor.toInt(), SIGTERM)
        }

        private fun signal(target: Int, signal: Int) {
            val result = library.getFunction("kill").invokeInt(arrayOf<Any>(target, signal))
            val error = Native.getLastError()
            if (result != 0 && error != ESRCH) throw IOException("kill $target failed with errno $error")
        }
    }
}
