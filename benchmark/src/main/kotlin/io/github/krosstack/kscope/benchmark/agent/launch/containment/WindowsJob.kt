package io.github.krosstack.kscope.benchmark.agent.launch.containment

import com.sun.jna.Function
import com.sun.jna.Memory
import com.sun.jna.Native
import com.sun.jna.NativeLibrary
import java.io.Closeable
import java.io.IOException

internal class WindowsJob : ProcessContainment {
    private val job = function("CreateJobObjectW").invokePointer(arrayOf(null, null))
        ?: throw failure("CreateJobObjectW")

    init {
        var assigned = false
        Closeable { if (!assigned) close() }.use {
            configure()
            val current = function("GetCurrentProcess").invokePointer(emptyArray<Any>())
            if (function("AssignProcessToJobObject").invokeInt(arrayOf(job, current)) == 0) {
                throw failure("AssignProcessToJobObject")
            }
            assigned = true
        }
    }

    override fun close() {
        if (function("CloseHandle").invokeInt(arrayOf(job)) == 0) throw failure("CloseHandle")
    }

    private fun configure() {
        val size = if (Native.POINTER_SIZE == Long.SIZE_BYTES) INFORMATION_SIZE_64 else INFORMATION_SIZE_32
        Memory(size).use { information ->
            information.clear()
            information.setInt(LIMIT_FLAGS_OFFSET, KILL_ON_JOB_CLOSE)
            if (function("SetInformationJobObject").invokeInt(
                    arrayOf(job, EXTENDED_LIMIT_INFORMATION, information, size.toInt()),
                ) == 0
            ) {
                throw failure("SetInformationJobObject")
            }
        }
    }

    private companion object {
        const val INFORMATION_SIZE_64 = 144L
        const val INFORMATION_SIZE_32 = 112L
        const val LIMIT_FLAGS_OFFSET = 16L
        const val KILL_ON_JOB_CLOSE = 0x00002000
        const val EXTENDED_LIMIT_INFORMATION = 9
        val library: NativeLibrary = NativeLibrary.getInstance("kernel32")

        fun function(name: String): Function = library.getFunction(name, Function.ALT_CONVENTION)

        fun failure(operation: String): IOException =
            IOException("$operation failed with Windows error ${Native.getLastError()}")
    }
}
