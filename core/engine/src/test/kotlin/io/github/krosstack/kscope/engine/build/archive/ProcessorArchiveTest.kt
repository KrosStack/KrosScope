package io.github.krosstack.kscope.engine.build.archive

import kotlin.test.Test
import kotlin.test.assertEquals

class ProcessorArchiveTest {
    @Test
    fun `archive module edges preserve the processor role`() {
        JvmLibraryWorkspace().use { workspace ->
            workspace.draft.dependsOnFile(
                workspace.client,
                "client/libs/text-1.0.0.jar",
                attributes = mapOf("configuration" to "kapt", "gradle.dependency.role" to "processor"),
            )

            assertEquals("processor", workspace.links().relationships.single().attributes["gradle.dependency.role"])
        }
    }
}
