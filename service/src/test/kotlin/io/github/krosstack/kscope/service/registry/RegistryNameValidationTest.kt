package io.github.krosstack.kscope.service.registry

import io.github.krosstack.kscope.engine.RegisteredRepository
import io.github.krosstack.kscope.service.trust.WorkspaceKey
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals

class RegistryNameValidationTest {
    @TempDir
    lateinit var root: Path

    @Test
    fun `an invalid stored repository name makes the registry unreadable`() {
        val invalid = listOf("../kit", "kit/child", "kit\\child", ".hidden", "", "a".repeat(101))
        invalid.forEach { name ->
            val workspace = RegisteredWorkspace(listOf(RegisteredRepository(name, root.resolve("kit"))))
            val text = RegistryFileText.render(mapOf(WorkspaceKey.of(root) to workspace))
            val file = root.resolve(RepositoryRegistry.FILE_NAME)
            Files.writeString(file, text)
            val registry = RepositoryRegistry(file)

            assertEquals(false, registry.isReadable(), name)
            assertEquals(null, registry.change(root) { it to "changed" }, name)
            assertEquals(text, Files.readString(file), name)
        }
    }

    @Test
    fun `stored names accept the same safe segments as registration`() {
        val names = listOf("kit", "Kit_2.0-beta", "a".repeat(100))
        names.forEach { name ->
            val workspace = RegisteredWorkspace(listOf(RegisteredRepository(name, root.resolve("kit"))))
            val expected = mapOf(WorkspaceKey.of(root) to workspace)
            val text = RegistryFileText.render(expected)

            assertEquals(expected, RegistryFileParser.parse(text))
        }
    }
}
