package io.github.krosstack.kscope.analyzer.kotlin.worker.outline

import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals

class LambdaHelperOutlineTest {
    private val fixture = OutlineFixture()

    @AfterTest
    fun closeFixture() = fixture.close()

    private val plugin = """
        package acme

        import org.gradle.api.Plugin
        import org.gradle.api.Project

        fun configureProject(block: () -> Unit) { block() }

        class AcmePlugin : Plugin<Project> {
            override fun apply(target: Project) {
                configureProject { group = "org.acme" }
            }
        }
    """.trimIndent()

    @Test
    fun `a helper that is given an assignment-only lambda is reported as not inlined`() {
        val outline = fixture.ofSourceTexts(mapOf("src/AcmePlugin.kt" to plugin)).getValue("src/AcmePlugin.kt")

        assertEquals(listOf("configureProject"), outline.pluginClasses.single().notInlined)
    }
}
