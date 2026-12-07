package io.github.krosstack.kscope.analyzer.kotlin.worker.outline.selection

import io.github.krosstack.kscope.analyzer.kotlin.worker.aa.ScriptParser
import io.github.krosstack.kscope.analyzer.kotlin.worker.outline.HelperReceiver
import io.github.krosstack.kscope.analyzer.kotlin.worker.outline.ReadScope
import io.github.krosstack.kscope.analyzer.kotlin.worker.outline.ReceiverTypes
import io.github.krosstack.kscope.analyzer.kotlin.worker.outline.SourceSymbols
import io.github.krosstack.kscope.analyzer.kotlin.worker.outline.helperReceiver
import org.jetbrains.kotlin.psi.KtClass
import org.jetbrains.kotlin.psi.KtNamedFunction
import org.jetbrains.kotlin.psi.KtQualifiedExpression
import org.jetbrains.kotlin.psi.psiUtil.collectDescendantsOfType
import kotlin.test.assertEquals

internal fun assertOtherReceiver(body: String, owners: List<String> = emptyList(), alias: String = "self") {
    assertLocalReceiver(body, HelperReceiver.OTHER, owners, alias)
}

internal fun assertLocalReceiver(body: String, receiver: HelperReceiver, owners: List<String>, alias: String = "self") {
    ScriptParser().use { parser ->
        val file = parser.parse(
            "ConventionPlugin.kt",
            """
                class Helpers : Throwable() { fun setup(project: Project) {} }
                class ConventionPlugin : Plugin<Project> {
                    val $alias: ConventionPlugin = this
                    fun setup(project: Project) {}
                    override fun apply(target: Project) { val $alias = this; $body }
                }
            """.trimIndent(),
        )
        val owner = file.declarations.filterIsInstance<KtClass>().single { it.name == "ConventionPlugin" }
        val entry = owner.declarations.filterIsInstance<KtNamedFunction>().single { it.name == "apply" }
        val call = entry.collectDescendantsOfType<KtQualifiedExpression>().single { it.text == "$alias.setup(target)" }
        val scope = ReadScope(0, listOf(entry), setOf("target"), owner)

        assertEquals(receiver, helperReceiver(call, scope))
        assertEquals(
            owners,
            ReceiverTypes(SourceSymbols(listOf(file))).owners(call.receiverExpression, scope).map {
                it.name
            },
        )
    }
}
