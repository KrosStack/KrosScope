package io.github.krosstack.kscope.service.lookup

import io.github.krosstack.kscope.model.SymbolId
import io.github.krosstack.kscope.service.KrosScope
import io.github.krosstack.kscope.service.analysis.SampleWorkspace
import io.github.krosstack.kscope.service.resolveNode

internal object MemberWorkspace {
    fun <T> within(block: (KrosScope) -> T): T = SampleWorkspace("tests").use { sample ->
        sample.write(
            "core/src/main/kotlin/sample/Owner.kt",
            "package sample\nclass Owner { fun kt() = Unit }\n",
        )
        sample.write(
            "core/src/main/kotlin/sample/tests/Members.kt",
            """
            package sample.tests

            class Outer {
                class Inner {
                    fun greet() = Unit
                    fun greet(value: Int) = value
                    fun String.shown() = Unit
                }
            }
            class Other { fun greet() = Unit }
            class Holder { fun String.run() = Unit }
            class Receiver
            fun Receiver.onboarding() = Unit
            fun String.onboarding() = Unit
            val Receiver.caption: String get() = "caption"
            """.trimIndent() + "\n",
        )
        KrosScope.open(sample.root).use { scope ->
            scope.scan()
            block(scope)
        }
    }

    fun names(scope: KrosScope, query: String): List<String> = scope.resolveNode(query).candidates.map {
        scope.graph().symbol(SymbolId(it))?.qualifiedName ?: it
    }
}
