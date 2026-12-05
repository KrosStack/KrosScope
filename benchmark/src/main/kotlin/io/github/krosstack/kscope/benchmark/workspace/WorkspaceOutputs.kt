package io.github.krosstack.kscope.benchmark.workspace

import io.github.krosstack.kscope.spi.containment.ContainedPaths
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.Path
import java.nio.file.StandardOpenOption
import java.time.LocalDateTime
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.io.path.readText

@Serializable
internal data class BuildOutputs(val outputs: List<BuildOutput>)

/** A file that a build leaves on disk: a JAR with the listed [entries], or a text file holding [text]. */
@Serializable
internal data class BuildOutput(
    val path: String,
    val kind: String,
    val entries: List<String> = emptyList(),
    val text: String = "",
)

/** Reads the list of build outputs of the workspace and writes the files it names below a root. */
internal object WorkspaceOutputs {
    private const val JAR = "jar"
    private const val MANIFEST = "META-INF/MANIFEST.MF"
    private const val MANIFEST_TEXT = "Manifest-Version: 1.0\n"
    private val FIXED_ENTRY_TIME = LocalDateTime.of(1980, 1, 1, 0, 0)
    private val json = Json { ignoreUnknownKeys = true }

    fun load(file: Path): BuildOutputs = json.decodeFromString(BuildOutputs.serializer(), file.readText())

    fun write(root: Path, outputs: BuildOutputs) {
        outputs.outputs.forEach { output ->
            val target = contained(root, output.path)
            Files.createDirectories(target.parent)
            Files.deleteIfExists(target)
            if (output.kind == JAR) {
                writeJar(target, output.entries)
            } else {
                Files.writeString(target, output.text, StandardOpenOption.CREATE_NEW)
            }
        }
    }

    private fun contained(root: Path, path: String): Path {
        val target = root.resolve(path).normalize()
        val existing = generateSequence(target.parent) { it.parent }
            .first { Files.exists(it, LinkOption.NOFOLLOW_LINKS) }
        require(target.startsWith(root.normalize()) && ContainedPaths.isLinkFree(root, existing)) {
            "The output $path lies outside the workspace"
        }
        return target
    }

    private fun writeJar(target: Path, entries: List<String>) {
        ZipOutputStream(Files.newOutputStream(target, StandardOpenOption.CREATE_NEW)).use { jar ->
            entries.forEach { entry ->
                jar.putNextEntry(ZipEntry(entry).apply { timeLocal = FIXED_ENTRY_TIME })
                if (entry == MANIFEST) jar.write(MANIFEST_TEXT.toByteArray())
                jar.closeEntry()
            }
        }
    }
}
