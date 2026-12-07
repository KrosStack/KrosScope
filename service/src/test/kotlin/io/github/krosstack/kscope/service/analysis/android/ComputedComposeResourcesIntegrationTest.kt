package io.github.krosstack.kscope.service.analysis.android

import io.github.krosstack.kscope.service.KrosScope
import io.github.krosstack.kscope.service.analysis.SampleWorkspace
import io.github.krosstack.kscope.spi.graph.SymbolQuery
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ComputedComposeResourcesIntegrationTest {
    @Test
    fun `an unchanged scan keeps the computed resource setting and skips the default resource class`() {
        SampleWorkspace("cmp").use { sample ->
            sample.write(
                "ui/build.gradle.kts",
                """
                plugins {
                    kotlin("multiplatform")
                    id("org.jetbrains.compose")
                }
                kotlin { jvm() }
                compose.resources { packageOfResClass = resourcePackage() }
                """.trimIndent(),
            )
            KrosScope.open(sample.root).use { service ->
                val first = service.scan()
                val notes = first.diagnostics.entries.filter { it.code == "compose.res.setting-unresolved" }
                assertEquals(1, notes.size)
                assertTrue(notes.single().message.contains("compose.resources.packageOfResClass"))
                assertNoRes(service)

                val second = service.scan()
                assertEquals(notes, second.diagnostics.entries.filter { it.code == "compose.res.setting-unresolved" })
                assertNoRes(service)
                val module = service.graph().structure().modules.single { it.path == ":ui" }
                assertTrue("compose.resources.packageOfResClass" in module.unresolvedSettings)
            }
        }
    }

    private fun assertNoRes(service: KrosScope) {
        val graph = service.graph()
        val model = graph.structure()
        val module = model.modules.single { it.path == ":ui" }
        val sourceSets = model.sourceSets.filter { it.module == module.id }.map { it.id }.toSet()
        assertTrue(graph.symbols(SymbolQuery(name = "Res")).none { it.scope.sourceSet in sourceSets })
    }
}
