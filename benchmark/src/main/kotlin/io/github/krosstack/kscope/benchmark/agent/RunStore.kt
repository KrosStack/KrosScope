package io.github.krosstack.kscope.benchmark.agent

import io.github.krosstack.kscope.benchmark.git.RunDirectoryLock
import kotlinx.serialization.SerializationException
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption

internal class RunStore(private val root: Path) {
    private val runs = root.resolve("runs")

    fun <T> locked(operation: () -> T): T = RunDirectoryLock(root).locked(operation)

    fun bind(binding: RunBinding): String? = locked {
        Files.createDirectories(runs)
        val bound = binding()
        when {
            !Files.exists(root.resolve(BINDING)) -> record(binding)
            bound == null || bound.copy(repeats = binding.repeats) != binding -> MISMATCH
            binding.repeats > bound.repeats -> record(binding)
            else -> null
        }
    }

    fun binding(): RunBinding? {
        val marker = root.resolve(BINDING)
        if (!Files.isRegularFile(marker)) return null
        return try {
            agentJson.decodeFromString<RunBinding>(Files.readString(marker))
        } catch (_: SerializationException) {
            null
        }
    }

    fun load(key: String): RunRecord? {
        val file = runs.resolve("$key.json")
        if (!Files.isRegularFile(file)) return null
        return try {
            agentJson.decodeFromString<RunRecord>(Files.readString(file))
        } catch (_: SerializationException) {
            null
        }
    }

    fun save(record: RunRecord) {
        val verification = record.verification
        val stored = if (verification?.failure == null) {
            record
        } else {
            record.copy(verification = verification.copy(passed = null))
        }
        write(runs.resolve("${record.key}.json"), agentJson.encodeToString(stored))
    }

    fun logDirectory(key: String): Path = root.resolve("logs").resolve(key)

    fun records(): List<RunRecord> {
        if (!Files.isDirectory(runs)) return emptyList()
        return Files.list(runs).use { files ->
            files.filter { it.fileName.toString().endsWith(".json") }.sorted().toList()
        }.mapNotNull { file ->
            try {
                agentJson.decodeFromString<RunRecord>(Files.readString(file))
            } catch (_: SerializationException) {
                null
            } catch (_: IOException) {
                null
            }
        }
    }

    private fun record(binding: RunBinding): String? {
        write(root.resolve(BINDING), agentJson.encodeToString(binding))
        return null
    }

    private fun write(target: Path, text: String) {
        Files.createDirectories(target.parent)
        val temporary = Files.createTempFile(target.parent, ".run-", ".tmp")
        try {
            Files.writeString(temporary, text + "\n")
            Files.move(temporary, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
        } finally {
            Files.deleteIfExists(temporary)
        }
    }

    private companion object {
        const val BINDING = "binding.json"
        const val MISMATCH = "The run directory belongs to another agent, model, budget or prompt, or is unreadable."
    }
}
