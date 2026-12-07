package io.github.krosstack.kscope.service.semantic.process

import io.github.krosstack.kscope.service.trust.MachineDirectory
import java.io.IOException
import java.nio.file.DirectoryIteratorException
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.nio.file.NoSuchFileException
import java.nio.file.Path
import java.nio.file.attribute.BasicFileAttributes

internal object WorkerLaunch {
    private data class CrashLog(val path: Path, val modified: Long)

    private val readAttributes: (Path) -> BasicFileAttributes = {
        Files.readAttributes(it, BasicFileAttributes::class.java, NOFOLLOW_LINKS)
    }

    fun directory(): Path = MachineDirectory.resolve(System::getProperty, System::getenv).resolve("semantic-worker")

    fun start(command: List<String>): Process = builder(command, directory()).start()

    fun builder(
        command: List<String>,
        directory: Path,
        attributes: (Path) -> BasicFileAttributes = readAttributes,
    ): ProcessBuilder {
        val logs = Files.createDirectories(directory.toAbsolutePath())
        prune(logs, attributes)
        val errorFile = "-XX:ErrorFile=${logs.resolve("hs_err_pid%p.log")}"
        return ProcessBuilder(command.take(1) + errorFile + command.drop(1)).directory(logs.toFile())
    }

    fun prune(directory: Path = directory(), attributes: (Path) -> BasicFileAttributes = readAttributes) {
        snapshot(directory, attributes)
            .sortedWith(compareByDescending<CrashLog> { it.modified }.thenBy { it.path.toString() })
            .drop(KEPT_CRASH_LOGS).forEach { remove(it.path) }
    }

    private fun snapshot(directory: Path, attributes: (Path) -> BasicFileAttributes): List<CrashLog> = try {
        Files.newDirectoryStream(directory, "hs_err_pid*.log").use { entries ->
            entries.mapNotNull { entry -> read(entry, attributes) }
        }
    } catch (_: NoSuchFileException) {
        emptyList()
    } catch (failure: IOException) {
        report(failure)
        emptyList()
    } catch (failure: DirectoryIteratorException) {
        failure.cause?.let(::report)
        emptyList()
    }

    private fun read(path: Path, attributes: (Path) -> BasicFileAttributes): CrashLog? = try {
        val snapshot = attributes(path)
        if (snapshot.isRegularFile) CrashLog(path, snapshot.lastModifiedTime().toMillis()) else null
    } catch (_: NoSuchFileException) {
        null
    } catch (failure: IOException) {
        report(failure)
        null
    }

    private fun remove(path: Path): Boolean = try {
        Files.deleteIfExists(path)
    } catch (_: NoSuchFileException) {
        false
    } catch (failure: IOException) {
        report(failure)
        false
    }

    private fun report(failure: IOException) {
        System.err.println("Semantic worker crash logs could not be pruned: ${failure.message}")
    }

    private const val KEPT_CRASH_LOGS = 5
}
