package io.github.krosstack.kscope.benchmark.agent.workspace

import io.github.krosstack.kscope.benchmark.agent.launch.isWindows
import java.io.File
import java.net.URLClassLoader
import java.nio.file.Path

internal object PreparationCommand {
    fun of(input: Path): List<String> {
        val javaName = if (isWindows()) "java.exe" else "java"
        val java = Path.of(System.getProperty("java.home"), "bin", javaName).toAbsolutePath().normalize().toString()
        val properties = System.getProperties().stringPropertyNames().sorted().filter {
            it.startsWith("kscope.worker.") || it == "kscope.home"
        }.map { "-D$it=${System.getProperty(it)}" }
        return listOf(java, "-Djava.io.tmpdir=${input.parent}") + properties +
            listOf("-cp", classpath(), PreparationWorker::class.java.name, input.toString())
    }

    private fun classpath(): String {
        val loaders = generateSequence(PreparationWorker::class.java.classLoader) { it.parent }
        val urls = loaders.filterIsInstance<URLClassLoader>().flatMap { it.urLs.asSequence() }
            .filter { it.protocol == "file" }.map { Path.of(it.toURI()).toString() }.toList()
        val system = System.getProperty("java.class.path").split(File.pathSeparator).filter(String::isNotBlank)
        return (system + urls).distinct().joinToString(File.pathSeparator)
    }
}
