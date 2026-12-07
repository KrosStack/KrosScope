package io.github.krosstack.kscope.benchmark.agent.launch.containment

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException

internal class LifecycleProcess(private val exit: Int = 0, private val waitFails: Boolean = false) : Process() {
    override fun getOutputStream() = ByteArrayOutputStream()

    override fun getInputStream() = ByteArrayInputStream(byteArrayOf())

    override fun getErrorStream() = ByteArrayInputStream(byteArrayOf())

    override fun waitFor(): Int {
        if (waitFails) throw IOException("wait failed")
        return exit
    }

    override fun exitValue(): Int = exit

    override fun destroy() = Unit
}
