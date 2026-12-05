package io.github.krosstack.kscope.analyzer.kotlin.worker.outline

internal object MainResolutionCases {
    val all: List<ReferenceResolutionCase> = listOf(
        ReferenceResolutionCase(
            "override and base compete",
            mapOf(
                "ConventionPlugin.kt" to """
                    package acme
                    open class Base {
                        open fun setup(project: Project) { project.plugins.apply("application") }
                    }
                    class ConventionPlugin : Base(), Plugin<Project> {
                        override fun setup(project: Project) { project.plugins.apply("java") }
                        override fun apply(target: Project) { setup(target) }
                    }
                """.trimIndent(),
            ),
            inlined = false,
            notInlined = listOf("setup"),
        ),
        ReferenceResolutionCase(
            "alias and written namesake compete",
            mapOf(
                "Helpers.kt" to """
                    package conventions
                    fun configure(project: Project) { project.plugins.apply("java") }
                """.trimIndent(),
                "Unrelated.kt" to """
                    package unrelated
                    fun setup(project: Project) { project.plugins.apply("application") }
                """.trimIndent(),
                "ConventionPlugin.kt" to """
                    package acme
                    import conventions.configure as setup
                    class ConventionPlugin : Plugin<Project> {
                        override fun apply(target: Project) { setup(target) }
                    }
                """.trimIndent(),
            ),
            inlined = false,
            notInlined = listOf("setup"),
        ),
        ReferenceResolutionCase(
            "same named bases compete",
            mapOf(
                "Base.kt" to """
                    package actual
                    open class Base {
                        fun setup(project: Project) { project.plugins.apply("java") }
                    }
                """.trimIndent(),
                "Unrelated.kt" to """
                    package unrelated
                    open class Base {
                        fun setup(project: Project) { project.plugins.apply("application") }
                    }
                """.trimIndent(),
                "ConventionPlugin.kt" to """
                    package acme
                    import actual.Base
                    class ConventionPlugin : Base(), Plugin<Project> {
                        override fun apply(target: Project) { setup(target) }
                    }
                """.trimIndent(),
            ),
            inlined = false,
            notInlined = listOf("setup"),
        ),
    )
}
