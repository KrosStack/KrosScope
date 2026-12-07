package io.github.krosstack.kscope.analyzer.kotlin.worker.outline.selection.lambdas

import io.github.krosstack.kscope.analyzer.kotlin.worker.outline.selection.binding.assertLambdaName
import kotlin.test.Test

class LambdaCallableCandidateTest {
    @Test
    fun `a constructor callable property namesake counts`() {
        assertLambdaName(
            "with(target) { setup(target) }",
            selected = false,
            declarations = "class Other(val setup: (Project) -> Unit)",
        )
    }

    @Test
    fun `a callable property with a type alias counts`() {
        assertLambdaName(
            "with(target) { setup(target) }",
            selected = false,
            declarations = "typealias Action = (Project) -> Unit; object Other { val setup: Action = external() }",
        )
    }

    @Test
    fun `a property with an invoke operator counts`() {
        assertLambdaName(
            "with(target) { setup(target) }",
            selected = false,
            declarations = """
                class Action { operator fun invoke(project: Project) {} }
                object Other { val setup: Action = Action() }
            """.trimIndent(),
        )
    }

    @Test
    fun `a visible local callable property counts when its arguments bind`() {
        assertLambdaName("val setup: (Project) -> Unit = {}; with(target) { this.setup(target) }", selected = false)
    }

    @Test
    fun `a nullable function property counts as a candidate`() {
        assertLambdaName(
            "with(target) { setup(target) }",
            selected = false,
            declarations = "object Other { val setup: ((Project) -> Unit)? = null }",
        )
    }

    @Test
    fun `an inferred callable constructor property counts`() {
        assertLambdaName(
            "with(target) { setup(target) }",
            selected = false,
            declarations = """
                class Action { operator fun invoke(project: Project) {} }
                object Other { val setup = Action() }
            """.trimIndent(),
        )
    }

    @Test
    fun `a callable property alias counts`() {
        assertLambdaName(
            "with(target) { setup(target) }",
            selected = false,
            declarations = "object Other { val action = {}; val setup = action }",
        )
    }

    @Test
    fun `a local callable parameter counts`() {
        assertLambdaName(
            "external { setup: (Project) -> Unit -> with(target) { this.setup(target) } }",
            selected = false,
        )
    }
}
