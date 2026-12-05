package io.github.krosstack.kscope.cli.service

import io.github.krosstack.kscope.cli.service.entry.CommandOutcome
import io.github.krosstack.kscope.cli.service.entry.EntryFactory
import io.github.krosstack.kscope.cli.service.entry.RecordingRunner
import io.github.krosstack.kscope.cli.service.entry.Removal
import io.github.krosstack.kscope.cli.service.entry.SystemEntries
import io.github.krosstack.kscope.cli.service.entry.WindowsRunEntry
import io.github.krosstack.kscope.cli.service.entry.result.Installation
import io.github.krosstack.kscope.cli.service.home.ServiceFile
import io.github.krosstack.kscope.cli.service.home.ServiceLimits
import io.github.krosstack.kscope.cli.service.launch.LaunchArguments
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ServiceInstallTest {
    private val installed = "Installed. The service starts with your session; start it now with `kscope service start`."

    private fun install(home: Path, entry: FakeSessionEntry, starter: RecordingStarter = RecordingStarter()) =
        runServiceWith(home, listOf("install"), EntryFactory { entry }, starter)

    @Test
    fun `install registers the entry with the launch of start, and does not start the service`() =
        inServiceHome { home ->
            ServiceFile(home.resolve("service.toml")).write(emptyList(), ServiceLimits(memoryMib = 512))
            val entry = FakeSessionEntry()
            val starter = RecordingStarter()

            val result = install(home, entry, starter)

            assertEquals(0, result.statusCode, result.output)
            assertEquals(listOf(installed), result.stdoutLines())
            val launch = entry.installed.single()
            assertEquals(SAMPLE_JVM.executable, launch.executable)
            assertTrue("-Xmx512m" in launch.arguments, launch.arguments.toString())
            assertEquals(listOf("service", "run", "--log"), launch.arguments.takeLast(3))
            assertTrue(starter.launches.isEmpty())
        }

    @Test
    fun `a refused install prints the reason on standard error and exits with 1`() = inServiceHome { home ->
        val message = "Windows said no.\nOutput of the program."
        val entry = FakeSessionEntry(installation = { Installation.Refused(message) })

        val result = install(home, entry)

        assertEquals(1, result.statusCode, result.output)
        assertEquals("", result.stdout)
        assertEquals(message, result.stderr.trimEnd())
    }

    @Test
    fun `an error while registering is reported and exits with 1`() = inServiceHome { home ->
        val entry = FakeSessionEntry(installation = { throw IOException("the disk is full") })

        val result = install(home, entry)

        assertEquals(1, result.statusCode, result.output)
        assertEquals("error: the disk is full", result.stderr.trimEnd())
    }

    @Test
    fun `install reports a service toml that cannot be read and registers nothing`() = inServiceHome { home ->
        Files.writeString(home.resolve("service.toml"), "workspaces = 5\n")
        val entry = FakeSessionEntry()

        val result = install(home, entry)

        assertEquals(1, result.statusCode, result.output)
        assertTrue(result.stderr.startsWith("error: "), result.stderr)
        assertTrue(entry.installed.isEmpty())
    }

    @Test
    fun `on a system without an entry install is refused and writes nothing`() = inServiceHome { home ->
        val entries = SystemEntries("Plan 9", home, { null }, RecordingRunner())

        val result = runServiceWith(home, listOf("install"), entries)

        assertEquals(1, result.statusCode, result.output)
        assertEquals(
            "Starting with the session is not supported on Plan 9; use `kscope service start`.",
            result.stderr.trimEnd(),
        )
        val written = Files.list(home).use { files -> files.map { it.fileName.toString() }.toList() }
        assertEquals(emptyList(), written - "service.toml.lock")
    }

    @Test
    fun `install through the Windows entry writes launch args and runs reg import each time`() = inServiceHome { home ->
        val runner = RecordingRunner { CommandOutcome.Finished(0, "") }
        val entries = EntryFactory { WindowsRunEntry(it, runner, mapOf("SystemRoot" to "C:\\Windows")::get) }

        val first = runServiceWith(home, listOf("install"), entries)
        val second = runServiceWith(home, listOf("install"), entries)

        assertEquals(listOf(installed), first.stdoutLines())
        assertEquals(listOf(installed), second.stdoutLines())
        assertEquals(2, runner.commands.size)
        assertEquals(runner.commands.first(), runner.commands.last())
        assertEquals("import", runner.commands.first()[1])
        val written = LaunchArguments.parse(Files.readString(home.resolve("launch.args")))
        assertTrue("-Dkscope.service.home=$home" in written, written.toString())
        assertTrue(Files.exists(home.resolve("launch.args")))
    }

    @Test
    fun `two installs of one service home never register at the same time`() = inServiceHome { home ->
        val inside = AtomicInteger()
        val peak = AtomicInteger()
        val both = CountDownLatch(2)
        fun entry() = FakeSessionEntry(installation = {
            peak.accumulateAndGet(inside.incrementAndGet()) { a, b -> maxOf(a, b) }
            both.countDown()
            both.await(1, TimeUnit.SECONDS)
            inside.decrementAndGet()
            Installation.Installed
        })
        val executor = Executors.newFixedThreadPool(2)
        try {
            val runs = List(2) { executor.submit<Int> { install(home, entry()).statusCode } }

            assertEquals(listOf(0, 0), runs.map { it.get(30, TimeUnit.SECONDS) })
            assertEquals(1, peak.get())
        } finally {
            executor.shutdownNow()
        }
    }

    @Test
    fun `the lock file that coordinates the service home stays after an install`() = inServiceHome { home ->
        assertEquals(0, install(home, FakeSessionEntry()).statusCode)

        assertTrue(Files.exists(home.resolve("service.toml.lock")))
    }

    @Test
    fun `uninstall waits until installation has finished registering`() {
        inServiceHome { home ->
            val order = CopyOnWriteArrayList<String>()
            val uninstallEntry = FakeSessionEntry(removal = {
                order += "uninstall"
                Removal.Removed
            })
            val uninstall = Thread {
                runServiceWith(home, listOf("uninstall"), EntryFactory { uninstallEntry })
            }
            val installEntry = FakeSessionEntry(installation = {
                uninstall.start()
                awaitWaitingOrFinished(uninstall)
                order += "install"
                Installation.Installed
            })

            try {
                assertEquals(0, install(home, installEntry).statusCode)
            } finally {
                uninstall.join(TimeUnit.SECONDS.toMillis(30))
            }

            assertEquals(false, uninstall.isAlive)
            assertEquals(listOf("install", "uninstall"), order.toList())
            assertTrue(Files.exists(home.resolve("service.toml.lock")))
        }
    }

    private fun awaitWaitingOrFinished(thread: Thread) {
        val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(30)
        while (thread.state != Thread.State.WAITING && thread.state != Thread.State.TERMINATED) {
            check(System.nanoTime() < deadline) { "Uninstall did not reach the entry or wait for installation" }
            Thread.onSpinWait()
        }
    }
}
