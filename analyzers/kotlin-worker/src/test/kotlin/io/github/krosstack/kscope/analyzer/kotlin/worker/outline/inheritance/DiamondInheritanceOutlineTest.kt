package io.github.krosstack.kscope.analyzer.kotlin.worker.outline.inheritance

import io.github.krosstack.kscope.analyzer.kotlin.worker.outline.OutlineFixture
import io.github.krosstack.kscope.analyzer.kotlin.worker.outline.literals
import org.junit.jupiter.api.assertTimeoutPreemptively
import java.time.Duration
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DiamondInheritanceOutlineTest {
    @Test
    fun `a helper inherited through thirty diamond layers is followed`() {
        val layers = (1 until 30).joinToString("\n") { layer ->
            """
                interface Left$layer : Left${layer - 1}, Right${layer - 1}
                interface Right$layer : Left${layer - 1}, Right${layer - 1}
            """.trimIndent()
        }
        val source = """
            import org.gradle.api.Plugin
            import org.gradle.api.Project
            interface Left0 {
                fun setup(project: Project) { project.plugins.apply("java") }
            }
            interface Right0
            $layers
            class ConventionPlugin : Left29, Right29, Plugin<Project> {
                override fun apply(target: Project) { setup(target) }
            }
        """.trimIndent()
        val plugin = OutlineFixture().use { fixture ->
            assertTimeoutPreemptively(Duration.ofSeconds(OUTLINE_SECONDS)) {
                fixture.ofSourceTexts("ConventionPlugin.kt" to source).getValue("ConventionPlugin.kt")
            }.pluginClasses.single()
        }
        val helper = plugin.apply.single { it.name == "setup" }

        assertTrue(helper.inlined)
        assertEquals(emptyList(), plugin.notInlined)
        assertEquals(listOf("java"), helper.body.filter { it.name == "apply" }.flatMap { it.literals() })
    }

    @Test
    fun `an inheritance cycle leaves a helper opaque`() {
        val source = """
            import org.gradle.api.Plugin
            import org.gradle.api.Project
            interface First : Second {
                fun setup(project: Project) { project.plugins.apply("java") }
            }
            interface Second : First
            class ConventionPlugin : First, Plugin<Project> {
                override fun apply(target: Project) { setup(target) }
            }
        """.trimIndent()
        val plugin = OutlineFixture().use {
            it.ofSourceTexts("ConventionPlugin.kt" to source).getValue("ConventionPlugin.kt").pluginClasses.single()
        }
        val helper = plugin.apply.single { it.name == "setup" }

        assertFalse(helper.inlined)
        assertEquals(emptyList(), helper.body)
        assertEquals(listOf("setup"), plugin.notInlined)
    }
}

private const val OUTLINE_SECONDS = 20L
