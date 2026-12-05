package io.github.krosstack.kscope.analyzer.kotlin.worker.outline.selection.binding

internal fun assertLambdaName(
    body: String,
    selected: Boolean,
    declarations: String = "",
    ancestry: String = "",
    unread: List<String> = emptyList(),
) {
    assertBindingSelection(
        """
            $declarations
            class ConventionPlugin : ${ancestry}Plugin<Project> {
                private fun setup(project: Project) { project.plugins.apply("java") }
                override fun apply(target: Project) { $body }
            }
        """.trimIndent(),
        selected,
        unread = unread,
    )
}
