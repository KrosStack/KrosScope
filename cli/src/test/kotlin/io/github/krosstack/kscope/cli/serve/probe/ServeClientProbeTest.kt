package io.github.krosstack.kscope.cli.serve.probe

import com.sun.management.UnixOperatingSystemMXBean
import io.github.krosstack.kscope.cli.serve.ServeClient
import io.github.krosstack.kscope.cli.serve.ServeMetadata
import io.github.krosstack.kscope.cli.serve.ServeWire
import io.github.krosstack.kscope.service.KrosScope
import org.junit.jupiter.api.Assumptions.assumeTrue
import java.lang.management.ManagementFactory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

class ServeClientProbeTest {
    @Test
    fun `probing a port outside the valid range leaves no descriptor open`() {
        val system = ManagementFactory.getOperatingSystemMXBean()
        assumeTrue(system is UnixOperatingSystemMXBean)
        val descriptors = { (system as UnixOperatingSystemMXBean).openFileDescriptorCount }
        val metadata = ServeMetadata(
            ProcessHandle.current().pid(),
            INVALID_PORT,
            "t",
            KrosScope.toolVersion(),
            ServeWire.PROTOCOL,
            "then",
        )
        val before = descriptors()

        repeat(PROBES) { assertFalse(ServeClient.alive(metadata)) }

        assertEquals(before, descriptors())
    }

    private companion object {
        const val INVALID_PORT = 70_000
        const val PROBES = 20
    }
}
