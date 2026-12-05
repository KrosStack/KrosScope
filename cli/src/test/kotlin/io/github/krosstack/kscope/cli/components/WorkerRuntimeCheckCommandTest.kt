package io.github.krosstack.kscope.cli.components

import com.github.ajalt.clikt.testing.test
import io.github.krosstack.kscope.cli.command.DoctorCommand
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class WorkerRuntimeCheckCommandTest {
    @TempDir
    lateinit var root: Path

    @Test
    fun `install and doctor report the worker runtime refusal under the current JVM`() {
        val fixture = SemanticInstallFixture(root, "runtime-refused")
        fixture.install(fixture.worker.name)
        val installed = fixture.install(fixture.model.name)
        val doctor = DoctorCommand(fixture.directory).test(listOf("--workspace", root.toString()))
        assertEquals(1, installed.statusCode)
        assertEquals(0, doctor.statusCode)
        assertTrue(
            listOf(installed.stdout, doctor.stdout).all {
                it.contains("<jdk>") && it.contains("14.39.0.0") && it.contains("14.40.0.0") &&
                    it.contains("redistributable") && it.contains("precedence")
            },
        )
        assertTrue(fixture.stopped())
    }

    @Test
    fun `install and doctor report an unresolved precheck even when embedding succeeds`() {
        val fixture = SemanticInstallFixture(root, "runtime-unresolved")
        fixture.install(fixture.worker.name)
        val installed = fixture.install(fixture.model.name)
        val doctor = DoctorCommand(fixture.directory).test(listOf("--workspace", root.toString()))
        assertEquals(0, installed.statusCode)
        assertTrue(
            listOf(installed.stdout, doctor.stdout).all {
                it.contains("Semantic worker answered.") && it.contains("runtime version unresolved")
            },
        )
        assertTrue(fixture.stopped())
    }
}
