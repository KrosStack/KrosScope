package io.github.krosstack.kscope.analyzer.kotlin.worker.outline.selection.binding

import kotlin.test.Test

class LambdaNameRegressionTest {
    @Test
    fun `a nullable receiver cannot hide a foreign namesake`() {
        assertLambdaName(
            "val foreign: Foreign? = null; foreign?.run { setup(target) }",
            selected = false,
            declarations = "class Foreign { fun setup(p: Project) { p.plugins.apply(\"application\") } }",
        )
    }

    @Test
    fun `a class value cannot hide a companion namesake`() {
        assertLambdaName(
            "with(Foreign) { setup(target) }",
            selected = false,
            declarations = """
                class Foreign {
                    companion object { fun setup(p: Project) { p.plugins.apply("application") } }
                }
            """.trimIndent(),
        )
    }

    @Test
    fun `an extension contract cannot exclude a public namesake above an opaque receiver`() {
        assertLambdaName(
            "Foreign().run { this.setup(target) }",
            selected = false,
            declarations = """
                class Foreign : external.Base()
                fun Foreign.run(action: () -> Unit) {}
                class Other { fun setup(project: Project) {} }
            """.trimIndent(),
            unread = listOf("run"),
        )
    }

    @Test
    fun `an opaque receiver does not change the unique name rule`() {
        assertLambdaName(
            "Foreign().run { this.setup(target) }",
            selected = true,
            declarations = "class Foreign : external.Base(); fun Foreign.run(action: () -> Unit) {}",
            unread = listOf("run"),
        )
    }
}
