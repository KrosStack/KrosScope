package io.github.krosstack.kscope.engine.build.archive

import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals

class JvmLibraryDirectAarTest {
    private val workspace = JvmLibraryWorkspace()

    @AfterTest
    fun clean() = workspace.close()

    private fun vendoredAar() =
        JarFixtures.writeAar(workspace.base.resolve("application/client/libs/ui-2.0.aar"), "org/example/ui/Panel.class")

    @Test
    fun `a file dependency on an AAR is linked to the module that builds it`() {
        workspace.uiModule()
        workspace.draft.dependsOnFile(workspace.client, "client/libs/ui-2.0.aar")
        vendoredAar()

        val edge = workspace.links().relationships.single()

        assertEquals("ui-2.0.aar", edge.attributes["file"])
        assertEquals("matched", edge.attributes["content"])
    }

    @Test
    fun `an AAR below a directory dependency is linked to the module that builds it`() {
        workspace.uiModule()
        workspace.draft.dependsOnFile(workspace.client, "client/libs/")
        vendoredAar()

        assertEquals(listOf("ui-2.0.aar"), workspace.links().relationships.map { it.attributes["file"] })
    }
}
