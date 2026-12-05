package io.github.krosstack.kscope.analyzer.kotlin.worker.outline.selection.binding

internal fun assertReceiverRule(
    body: String,
    selected: Boolean,
    extra: String = "",
    unread: List<String> = emptyList(),
) {
    assertBindingSelection(
        """
            open class Base { fun setup() {} }
            class Foreign : Base()
            class Empty
            class Holder { fun setup() {}; class Nested }
            fun visit(action: (Foreign) -> Unit) {}
            fun ambiguous(action: Foreign.() -> Unit) {}
            fun ambiguous(action: Empty.() -> Unit) {}
            class ConventionPlugin : Plugin<Project> {
                val foreign: Foreign = Foreign()
                fun setup(project: Project) { project.plugins.apply("java") }
                $extra
                override fun apply(target: Project) { $body }
            }
        """.trimIndent(),
        selected,
        unread = unread,
    )
}
