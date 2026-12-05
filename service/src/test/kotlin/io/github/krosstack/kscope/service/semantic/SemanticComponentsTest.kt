package io.github.krosstack.kscope.service.semantic

import io.github.krosstack.kscope.service.components.ComponentDirectory
import io.github.krosstack.kscope.service.components.InstalledComponent
import org.junit.jupiter.api.io.TempDir
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull

class SemanticComponentsTest {
    @Test
    fun `the reservation is released when the worker cannot start`(@TempDir root: Path) {
        install(root, "semantic", mapOf("lib/placeholder" to ""))
        val descriptor = """{"name":"fake","revision":"test","dimensions":2,"quantization":"int8"}"""
        install(root, "semantic-model", mapOf("model/model.json" to descriptor))
        val reservations = root.resolve("reservations")
        val components = SemanticComponents(
            ComponentDirectory(root),
            OptionalProcessBudget(reservations),
            { emptyMap() },
        )
        val ready = assertIs<SemanticComponents.Opening.Ready>(components.open())
        Files.delete(root.resolve("semantic/1/lib/placeholder"))
        Files.delete(root.resolve("semantic/1/lib"))
        val failure = assertFailsWith<IOException> { ready.provider.cap("text", 1) }
        assertEquals("Missing worker payload: lib", failure.message)
        val held = Files.list(reservations).use { files ->
            files.filter { it.toString().endsWith(".reservation") }.count()
        }
        assertEquals(0L, held)
        ready.close()
    }

    @Test
    fun `indexing memory refusals remain admission failures instead of worker failures`(@TempDir root: Path) {
        install(root, "semantic", mapOf("lib/placeholder" to ""))
        val descriptor = """{"name":"fake","revision":"test","dimensions":2,"quantization":"int8"}"""
        install(root, "semantic-model", mapOf("model/model.json" to descriptor))
        val budget = OptionalProcessBudget(root.resolve("reservations"), allowanceMebibytes = { 1536L })
        val components = SemanticComponents(ComponentDirectory(root), budget, { emptyMap() })
        val ready = assertIs<SemanticComponents.Opening.Ready>(components.open())
        try {
            assertIs<OptionalProcessBudget.Reservation.Granted>(budget.reserve()).reservation.use {
                repeat(4) { assertAdmissionRefused(ready.provider) }
            }
            assertIs<OptionalProcessBudget.Reservation.Granted>(budget.reserve()).reservation.close()
        } finally {
            ready.close()
        }
        assertFalse(ready.provider.hasStarted)
    }

    private fun assertAdmissionRefused(provider: LazyWorkerProvider) {
        val failure = assertFailsWith<IOException> { provider.cap("text", 1) }
        assertEquals(IOException::class, failure::class)
        assertNull(provider.startupFailure)
    }

    private fun install(root: Path, name: String, files: Map<String, String>) {
        val target = Files.createDirectories(root.resolve("$name/1"))
        files.forEach { (path, content) ->
            val file = target.resolve(path)
            Files.createDirectories(file.parent)
            Files.writeString(file, content)
        }
        InstalledComponent.write(InstalledComponent(name, "1", target, files.keys.toList()))
    }
}
