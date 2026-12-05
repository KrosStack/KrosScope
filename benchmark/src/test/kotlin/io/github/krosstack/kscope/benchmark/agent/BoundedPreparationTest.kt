package io.github.krosstack.kscope.benchmark.agent

import io.github.krosstack.kscope.benchmark.agent.launch.isWindows
import io.github.krosstack.kscope.benchmark.agent.workspace.ContextPreparer
import io.github.krosstack.kscope.benchmark.agent.workspace.PreparationTimeout
import io.github.krosstack.kscope.benchmark.agent.workspace.WorkspaceFactory
import io.github.krosstack.kscope.benchmark.agent.workspace.WorkspacePreparation
import io.github.krosstack.kscope.context.TokenEstimators
import java.nio.file.Files
import java.nio.file.Path
import java.time.Duration
import java.util.concurrent.TimeUnit
import javax.tools.ToolProvider
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull

internal class BoundedPreparationTest : AgentRunnerFixture() {
    @Test
    fun `preparation that exceeds the remaining global allowance is stopped`() {
        val task = prepare()
        val stub = base.resolve("Preparing.java")
        Files.writeString(stub, STUB)
        val compiler = assertNotNull(ToolProvider.getSystemJavaCompiler())
        assertEquals(0, compiler.run(null, null, null, "-d", base.toString(), stub.toString()))
        val javaName = if (isWindows()) "java.exe" else "java"
        val java = Path.of(System.getProperty("java.home"), "bin", javaName).toString()
        val runRoot = temp.resolve("bounded")
        val preparation = WorkspacePreparation(WorkspaceFactory(), ContextPreparer(2000, TokenEstimators.create())) {
            listOf(java, "-cp", base.toString(), "Preparing")
        }

        val failure = assertFailsWith<PreparationTimeout> {
            preparation.prepare(task, Arm.B, runRoot, source, RunDeadline.after(Duration.ofSeconds(2)))
        }

        assertEquals("the global time limit ended the preparation", failure.message)
        val pid = Files.readString(runRoot.resolve("preparing.pid")).toLong()
        val process = ProcessHandle.of(pid)
        process.ifPresent { it.onExit().get(5, TimeUnit.SECONDS) }
        assertEquals(false, process.map { it.isAlive }.orElse(false))
    }

    private companion object {
        const val STUB = """
            public class Preparing {
                public static void main(String[] args) throws Exception {
                    java.nio.file.Files.writeString(
                        java.nio.file.Path.of("preparing.pid"), Long.toString(ProcessHandle.current().pid()));
                    Thread.sleep(120000);
                }
            }
        """
    }
}
