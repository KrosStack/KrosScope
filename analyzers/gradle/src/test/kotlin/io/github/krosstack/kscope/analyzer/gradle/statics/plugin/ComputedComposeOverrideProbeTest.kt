package io.github.krosstack.kscope.analyzer.gradle.statics.plugin

import io.github.krosstack.kscope.analyzer.gradle.statics.StaticWorkspace
import io.github.krosstack.kscope.analyzer.gradle.statics.module
import kotlin.test.Test
import kotlin.test.assertEquals

class ComputedComposeOverrideProbeTest {
    private fun attributesOf(later: String): Map<String, String> = StaticWorkspace("minimal").use { tree ->
        tree.write("settings.gradle", "rootProject.name = 'cmp'\ninclude ':app'\n")
        tree.write(
            "app/build.gradle",
            "plugins { id 'org.jetbrains.compose' }\n" +
                "compose.resources { packageOfResClass = 'old.resources'; publicResClass = true }\n$later\n",
        )
        tree.provided().module(":app").attributes.filterKeys { it.startsWith("compose.resources.") }
    }

    @Test
    fun `computed resource overrides discard the earlier literal package and visibility`() {
        assertEquals(
            mapOf("compose.resources.group" to "cmp"),
            attributesOf("compose.resources { packageOfResClass = resourcePackage(); publicResClass = exposed() }"),
        )
    }

    @Test
    fun `an absent visibility assignment retains its earlier value when the package is computed`() {
        assertEquals(
            mapOf(
                "compose.resources.group" to "cmp",
                "compose.resources.publicResClass" to "true",
            ),
            attributesOf("compose { resources { packageOfResClass = resourcePackage() } }"),
        )
    }

    @Test
    fun `blank literal resource settings stay known without restoring earlier values`() {
        val settings = listOf("''", "' '")
        val modules = settings.map { literal ->
            StaticWorkspace("minimal").use { tree ->
                tree.write("settings.gradle", "rootProject.name = 'cmp'\ninclude ':app'\n")
                tree.write(
                    "app/build.gradle",
                    "plugins { id 'org.jetbrains.compose' }\n" +
                        "group = 'old.group'\ncompose.resources { packageOfResClass = 'old.resources' }\n" +
                        "group = $literal\ncompose.resources { packageOfResClass = $literal }\n",
                )
                tree.provided().module(":app")
            }
        }

        val attributes = modules.map { module ->
            module.attributes.filterKeys { it.startsWith("compose.resources.") }
        }

        assertEquals(List(settings.size) { emptyMap<String, String>() }, attributes)
        assertEquals(List(settings.size) { emptyMap<String, String>() }, modules.map { it.unresolvedSettings })
    }
}
