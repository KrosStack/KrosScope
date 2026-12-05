package io.github.krosstack.kscope.benchmark.agent.workspace

import io.github.krosstack.kscope.benchmark.TempWorkspaces
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

internal object TempWorkspacesProbe {
    @JvmStatic
    fun main(args: Array<String>) {
        val owned = Path.of(args[0]).toRealPath()
        assertEquals(owned, Path.of(System.getProperty("java.io.tmpdir")).toRealPath())
        val before = allocated(owned)
        val other = Files.createDirectory(Path.of(args[1]))
        Files.writeString(other.resolve("edits.txt"), "agent edits\n")

        assertFailsWith<IllegalStateException> { TempWorkspaces.create(owned) }

        assertEquals(emptyList(), before)
        assertEquals(emptyList(), allocated(owned))
    }

    private fun allocated(owned: Path): List<Path> = Files.list(owned).use { paths ->
        paths.filter { it.fileName.toString().startsWith("kscope-agent-bench") }.sorted().toList()
    }
}
