package io.github.krosstack.kscope.benchmark.agent.launch.containment

import io.github.krosstack.kscope.benchmark.agent.launch.ProcessPhase
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path

internal object ProcessSupervisor {
    @JvmStatic
    fun main(arguments: Array<String>) {
        val files = SupervisorFiles(Path.of(arguments.single()))
        run(files)
    }

    fun run(
        files: SupervisorFiles,
        establish: () -> ProcessContainment = {
            ProcessContainment.establish { files.writeFailure(ProcessPhase.CLEANUP_PROCESSES, it) }
        },
        release: () -> Int = { System.`in`.read() },
        start: (ProcessBuilder) -> Process = { it.start() },
    ) {
        val containment = try {
            establish()
        } catch (error: IOException) {
            files.writeFailure(ProcessPhase.ESTABLISH_CONTAINMENT, error)
            return
        }
        try {
            containment.use {
                if (!release(files, release)) return
                runCommand(files, containment, start)
            }
        } catch (error: IOException) {
            files.writeFailure(ProcessPhase.CLEANUP_PROCESSES, error)
        }
    }

    private fun release(files: SupervisorFiles, read: () -> Int): Boolean = try {
        Files.createFile(files.ready)
        if (read() != START) throw IOException("Command release was not received")
        true
    } catch (error: IOException) {
        files.writeFailure(ProcessPhase.RELEASE_COMMAND, error)
        false
    }

    private fun runCommand(
        files: SupervisorFiles,
        containment: ProcessContainment,
        start: (ProcessBuilder) -> Process,
    ) {
        val process = try {
            synchronized(containment) { start(files.builder()) }
        } catch (error: IOException) {
            files.writeFailure(ProcessPhase.START_COMMAND, error)
            return
        }
        try {
            files.writeResult("exit", process.waitFor().toString())
        } catch (error: IOException) {
            files.writeFailure(ProcessPhase.WAIT, error)
        }
    }

    const val START = 1
}
