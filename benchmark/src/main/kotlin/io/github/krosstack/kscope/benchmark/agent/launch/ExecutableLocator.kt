package io.github.krosstack.kscope.benchmark.agent.launch

import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.InvalidPathException
import java.nio.file.Path
import java.util.Optional
import java.util.concurrent.ConcurrentHashMap

internal object ExecutableLocator {
    private val environment = System.getenv().toMap()
    private val resolved = ConcurrentHashMap<String, Optional<Path>>()

    fun command(command: List<String>): List<String> = try {
        val name = command.firstOrNull() ?: throw IOException("Executable command is empty")
        listOf(executable(name).toString()) + command.drop(1)
    } catch (error: InvalidPathException) {
        throw IOException("Invalid executable path: ${error.message}", error)
    } catch (error: SecurityException) {
        throw IOException("Executable lookup was denied: ${error.message}", error)
    }

    fun locate(name: String): Path? = resolved.computeIfAbsent(name) {
        Optional.ofNullable(find(it, environment))
    }.orElse(null)

    fun find(name: String, environment: Map<String, String> = System.getenv(), windows: Boolean = isWindows()): Path? {
        val search = environment.entries.firstOrNull { it.key.equals("PATH", ignoreCase = true) }?.value.orEmpty()
        val extensions = if (windows) windowsExtensions(name, environment) else listOf("")
        return search.split(File.pathSeparator).filter { it.isNotBlank() }.map { Path.of(it.trim('"')) }
            .filter { it.isAbsolute }.firstNotNullOfOrNull { directory ->
                extensions.map { directory.resolve(name + it).normalize() }
                    .firstOrNull { Files.isRegularFile(it) && (windows || Files.isExecutable(it)) }
            }
    }

    private fun executable(name: String): Path {
        val path = Path.of(name)
        return when {
            path.isAbsolute -> path.normalize()

            path.root != null || path.nameCount != 1 || '/' in name || '\\' in name ->
                throw IOException("Executable $name needs an explicit absolute workspace path")

            else -> locate(name) ?: throw IOException("Executable $name was not found on the harness PATH")
        }
    }

    private fun windowsExtensions(name: String, environment: Map<String, String>): List<String> {
        val configured = environment.entries.firstOrNull { it.key.equals("PATHEXT", ignoreCase = true) }?.value
        val listed = (configured ?: DEFAULT_EXTENSIONS).split(';').filter { it.isNotBlank() }
        return if ('.' in name) listOf("") else listed
    }

    private const val DEFAULT_EXTENSIONS = ".COM;.EXE;.BAT;.CMD"
}
