package io.github.krosstack.kscope.benchmark.agent.launch.containment

import io.github.krosstack.kscope.benchmark.agent.launch.ProcessRunner
import io.github.krosstack.kscope.benchmark.agent.launch.ProcessSpec
import io.github.krosstack.kscope.benchmark.agent.launch.isWindows
import java.nio.file.Files
import java.nio.file.Path
import java.time.Duration
import java.util.concurrent.CountDownLatch
import kotlin.system.exitProcess

internal object SupervisorShutdownProbe {
    @JvmStatic
    fun main(arguments: Array<String>) {
        val directory = Path.of(arguments.single())
        val java = Path.of(System.getProperty("java.home"), "bin", if (isWindows()) "java.exe" else "java")
        val spec = ProcessSpec(
            listOf(java.toString(), "-Dkscope.probe=$directory", "-version"),
            directory,
            System.getenv(),
            null,
            directory.resolve("stderr"),
        )
        Thread { if (System.`in`.read() == 1) exitProcess(0) }.start()
        val runner = ProcessRunner(beforeObservation = {
            val files = Files.list(Path.of(System.getProperty("java.io.tmpdir"))).use { paths ->
                paths.filter { Files.isRegularFile(it.resolve("request")) }
                    .filter { Files.readString(it.resolve("request")).contains(directory.fileName.toString()) }
                    .findFirst().orElseThrow()
            }
            Files.writeString(directory.resolve("supervisor-path"), files.toString())
            println("READY")
            System.out.flush()
            CountDownLatch(1).await()
        })
        runner.run(spec, directory.resolve("stdout"), Duration.ofSeconds(30))
    }
}
