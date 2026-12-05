package io.github.krosstack.kscope.engine.build

import kotlin.test.Test
import kotlin.test.assertEquals

class ProcessorCoordinateTest {
    @Test
    fun `coordinate module edges preserve the processor role`() {
        val draft = WorkspaceModelDraft()
        draft.repository("application")
        draft.repository("library")
        val app = draft.module("application", ":app")
        draft.module("library", ":model", ModuleSpec(publications = "org.example:model:1.2.0"))
        draft.dependsOn(
            app,
            "org.example:model",
            "1.2.0",
            extra = mapOf("configuration" to "ksp", "gradle.dependency.role" to "processor"),
        )

        assertEquals("processor", draft.resolve().relationships.single().attributes["gradle.dependency.role"])
    }
}
