package io.github.krosstack.kscope.engine.structure

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class IncludedBuildsArgumentTest {
    private fun included(script: String, name: String = "settings.gradle.kts"): List<String> =
        StructureWorkspace().use { workspace ->
            workspace.file(name, script)
            IncludedBuilds.declaredIn(workspace.root.resolve(name), workspace.root)
        }

    @Test
    fun `an includeBuild whose argument is computed names nothing`() {
        assertTrue(included("includeBuild(\"build-\" + \"logic\")\n").isEmpty())
    }

    @Test
    fun `an includeBuild with a configuration block or a second argument names its literal`() {
        assertEquals(listOf("tools"), included("includeBuild(\"tools\") { name = \"x\" }\n"))
        assertEquals(listOf("tools"), included("includeBuild(\"tools\", Action {})\n"))
        assertEquals(listOf("tools"), included("includeBuild 'tools'\n", name = "settings.gradle"))
    }
}
