package io.github.krosstack.kscope.engine.incremental

import io.github.krosstack.kscope.engine.RecordingProducer
import io.github.krosstack.kscope.engine.TwoRepositoryWorkspace
import io.github.krosstack.kscope.engine.coreRegistry
import io.github.krosstack.kscope.engine.structure.TestGit
import io.github.krosstack.kscope.model.OwnershipKind
import org.junit.jupiter.api.Assumptions.assumeTrue
import java.nio.file.Files
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals

class RepositoryIdentityFingerprintTest {
    private val producer = RecordingProducer("by-workspace", granularity = OwnershipKind.WORKSPACE)

    @BeforeTest
    fun requireGit() = assumeTrue(TestGit.available())

    @Test
    fun `a workspace unit is produced again when a file moves to the same path in another repository`() =
        TwoRepositoryWorkspace().use { workspace ->
            workspace.write("library/docs/Shared.kt", "class Shared\n")
            workspace.engine(coreRegistry(producer)).use { engine ->
                engine.update()
                producer.calls.clear()

                Files.delete(workspace.root.resolve("library/docs/Shared.kt"))
                workspace.write("application/docs/Shared.kt", "class Shared\n")
                engine.update()

                assertEquals(listOf("workspace"), producer.producedKeys)
            }
        }
}
